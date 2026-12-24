package com.swornhero.dynamicjoingreetings.config;

import com.google.gson.JsonObject;
import com.swornhero.dynamicjoingreetings.theme.AtomicFiles;
import com.swornhero.dynamicjoingreetings.theme.ClasspathResources;
import com.swornhero.dynamicjoingreetings.theme.Diagnostic;
import com.swornhero.dynamicjoingreetings.theme.FileFingerprint;
import com.swornhero.dynamicjoingreetings.theme.MessageMode;
import com.swornhero.dynamicjoingreetings.theme.ThemeIndex;
import com.swornhero.dynamicjoingreetings.theme.ThemeLoadResult;
import com.swornhero.dynamicjoingreetings.theme.ThemeLoader;
import com.swornhero.dynamicjoingreetings.theme.ThemeMode;
import com.swornhero.dynamicjoingreetings.theme.ThemeSeeder;
import com.swornhero.dynamicjoingreetings.theme.ThemeSettings;
import com.swornhero.dynamicjoingreetings.theme.ThemeStateStore;
import com.swornhero.dynamicjoingreetings.theme.TimedOverride;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;

public final class ConfigEngine {
    private static final Logger LOGGER =
            LoggerFactory.getLogger("dynamic-join-greetings");

    private final Path configFile;
    private final Path dataDirectory;
    private final Path themeRoot;
    private final ThemeStateStore stateStore;
    private final Clock clock;

    private RuntimeSnapshot snapshot;
    private FileFingerprint loadedConfigFingerprint = FileFingerprint.missing();
    private boolean initialized;

    public ConfigEngine(
            Path configFile,
            Path dataDirectory,
            Clock clock
    ) {
        this.configFile = configFile;
        this.dataDirectory = dataDirectory;
        this.themeRoot = dataDirectory.resolve("themes");
        this.stateStore = new ThemeStateStore(dataDirectory);
        this.clock = clock;
        this.snapshot = RuntimeSnapshot.disabled(
                DynamicJoinGreetingsConfig.createDefault(),
                "Configuration has not been loaded.",
                FileFingerprint.missing()
        );
    }

    public Path configFile() {
        return configFile;
    }

    public Path dataDirectory() {
        return dataDirectory;
    }

    public Path themeRoot() {
        return themeRoot;
    }

    public ThemeStateStore stateStore() {
        return stateStore;
    }

    public synchronized RuntimeSnapshot snapshot() {
        return snapshot;
    }

    public synchronized DynamicJoinGreetingsConfig config() {
        return snapshot.config;
    }

    public synchronized boolean initialize() {
        return loadInternal(false);
    }

    public synchronized boolean reload() {
        return loadInternal(true);
    }

    public synchronized void requireFreshFiles() throws IOException {
        FileFingerprint currentConfig = FileFingerprint.of(configFile);
        if (!currentConfig.matches(loadedConfigFingerprint)) {
            throw new IllegalStateException(
                    "Configuration files changed on disk. Run /joingreetings reload before making further changes."
            );
        }
    }

    public synchronized void writePrimaryConfig(JsonObject root)
            throws IOException {
        requireFreshFiles();
        ConfigValidator.validate(ConfigMigrator.toConfig(root));
        AtomicFiles.writeUtf8(configFile, ConfigMigrator.toJson(root));
        loadedConfigFingerprint = FileFingerprint.of(configFile);
    }

    public synchronized JsonObject readPrimaryTree() throws IOException {
        String json = Files.readString(configFile, StandardCharsets.UTF_8);
        return ConfigMigrator.parseObject(json);
    }

    public synchronized RuntimeSnapshot rebuildAfterMutation()
            throws IOException {
        RuntimeSnapshot rebuilt = buildSnapshot(true, FileFingerprint.of(configFile));
        snapshot = rebuilt;
        loadedConfigFingerprint = rebuilt.configFingerprint;
        return rebuilt;
    }

    private boolean loadInternal(boolean explicitReload) {
        try {
            Files.createDirectories(configFile.getParent());
            Files.createDirectories(dataDirectory);

            boolean createdDefault = false;
            if (Files.notExists(configFile)) {
                if (explicitReload && initialized && snapshot.greetingsActive) {
                    LOGGER.error(
                            "Configuration file {} is missing. The previous configuration remains active.",
                            configFile
                    );
                    return false;
                }

                byte[] defaults = ClasspathResources.readBytes(
                        "default-dynamic-join-greetings.json"
                );
                AtomicFiles.writeBytes(configFile, defaults);
                createdDefault = true;
                LOGGER.info("Created default configuration at {}.", configFile);
            }

            FileFingerprint fingerprint = FileFingerprint.of(configFile);
            String json = Files.readString(configFile, StandardCharsets.UTF_8);
            JsonObject root;
            try {
                root = ConfigMigrator.parseObject(json);
            } catch (RuntimeException exception) {
                return failLoad(
                        explicitReload,
                        fingerprint,
                        "Configuration JSON is malformed: " + exception.getMessage(),
                        exception
                );
            }

            int version;
            try {
                version = ConfigMigrator.readVersion(root);
            } catch (RuntimeException exception) {
                return failLoad(
                        explicitReload,
                        fingerprint,
                        exception.getMessage(),
                        exception
                );
            }

            if (version > 2) {
                return failLoad(
                        explicitReload,
                        fingerprint,
                        "Refusing to downgrade future configVersion: " + version,
                        null
                );
            }

            boolean migrated = false;
            if (version == 1) {
                byte[] originalBytes = Files.readAllBytes(configFile);
                Path backup = configFile.resolveSibling(
                        configFile.getFileName() + ".v1.bak"
                );
                AtomicFiles.backupWithoutOverwrite(configFile, backup);
                if (!Files.exists(backup)) {
                    Files.write(backup, originalBytes);
                }

                migrated = ConfigMigrator.migrateV1ToV2(root);
                DynamicJoinGreetingsConfig migratedConfig =
                        ConfigMigrator.toConfig(root);
                ConfigValidator.validate(migratedConfig);
                AtomicFiles.writeUtf8(configFile, ConfigMigrator.toJson(root));
                fingerprint = FileFingerprint.of(configFile);
                LOGGER.info(
                        "Migrated configuration to version 2 and left themes OFF to preserve live greeting behavior. "
                                + "Backup: {}. Enable calendar themes with /joingreetings theme auto.",
                        backup
                );
            } else {
                ConfigMigrator.fillMissingThemeDefaults(root, false);
            }

            DynamicJoinGreetingsConfig loadedConfig = ConfigMigrator.toConfig(root);
            ConfigValidator.validate(loadedConfig);

            seedThemes();

            RuntimeSnapshot built = buildSnapshot(
                    explicitReload,
                    fingerprint
            );

            snapshot = built;
            loadedConfigFingerprint = fingerprint;
            initialized = true;

            if (createdDefault) {
                LOGGER.info("Fresh installation is using AUTO theme mode.");
            } else if (!migrated) {
                LOGGER.info("Loaded configuration from {}.", configFile);
            }

            for (Diagnostic diagnostic : built.diagnostics) {
                LOGGER.warn("{}", diagnostic.formatted());
            }

            return true;
        } catch (Exception exception) {
            return failLoad(
                    explicitReload,
                    loadedConfigFingerprint,
                    exception.getMessage(),
                    exception
            );
        }
    }

    private RuntimeSnapshot buildSnapshot(
            boolean explicitReload,
            FileFingerprint fingerprint
    ) throws IOException {
        String json = Files.readString(configFile, StandardCharsets.UTF_8);
        JsonObject root = ConfigMigrator.parseObject(json);
        ConfigMigrator.fillMissingThemeDefaults(root, false);
        DynamicJoinGreetingsConfig config = ConfigMigrator.toConfig(root);
        ConfigValidator.validate(config);

        ThemeLoadResult themes = ThemeLoader.load(themeRoot, !explicitReload);
        if (explicitReload && themes.errorCount > 0) {
            throw new IllegalArgumentException(
                    "Theme files contain errors: " + themes.diagnostics
            );
        }

        ThemeSettings settings = toThemeSettings(config.themes);
        var runtimeState = stateStore.load();
        TimedOverride override = runtimeState.overrideOrNull();
        Instant now = clock.instant();
        if (override != null && !override.activeAt(now)) {
            override = null;
        }

        List<Diagnostic> diagnostics = new ArrayList<>(themes.diagnostics);
        boolean greetingsActive = config.enabled;
        String inactiveReason = greetingsActive
                ? null
                : "Greetings are disabled in the configuration.";

        freezeConfig(config);

        return new RuntimeSnapshot(
                config,
                settings,
                themes.themes,
                themes.byId,
                diagnostics,
                themes.disabledCount,
                themes.errorCount,
                override,
                greetingsActive,
                inactiveReason,
                fingerprint
        );
    }

    private void seedThemes() throws IOException {
        List<String> index;
        try {
            index = ThemeIndex.load();
        } catch (Exception exception) {
            LOGGER.error(
                    "Could not read bundled theme-index.json. Existing theme files will still be loaded.",
                    exception
            );
            Files.createDirectories(themeRoot.resolve("seasons"));
            Files.createDirectories(themeRoot.resolve("holidays"));
            Files.createDirectories(themeRoot.resolve("custom"));
            return;
        }

        ThemeSeeder.seed(dataDirectory, themeRoot, index);
    }

    private boolean failLoad(
            boolean explicitReload,
            FileFingerprint fingerprint,
            String reason,
            Exception exception
    ) {
        if (exception == null) {
            LOGGER.error(
                    "Could not load configuration from {}. {}",
                    configFile,
                    reason
            );
        } else {
            LOGGER.error(
                    "Could not load configuration from {}. {}",
                    configFile,
                    reason,
                    exception
            );
        }

        if (explicitReload && initialized) {
            LOGGER.error(
                    "Reload rejected. The last good configuration remains active."
            );
            return false;
        }

        snapshot = RuntimeSnapshot.disabled(
                DynamicJoinGreetingsConfig.createDefault(),
                "Greetings are disabled until the configuration is repaired: "
                        + reason,
                fingerprint
        );
        initialized = true;

        return false;
    }

    public static ThemeSettings toThemeSettings(
            DynamicJoinGreetingsConfig.ThemesSettings themes
    ) {
        return new ThemeSettings(
                themes.mode == null ? ThemeMode.OFF : themes.mode,
                ZoneId.of(themes.timezone),
                themes.timezone,
                themes.manualTheme,
                themes.seasonsEnabled,
                themes.holidaysEnabled,
                themes.customEventsEnabled,
                themes.fallbackToDefault,
                themes.messageMode == null ? MessageMode.REPLACE : themes.messageMode,
                themes.themedMessageChance
        );
    }

    private static void freezeConfig(DynamicJoinGreetingsConfig config) {
        if (config.firstJoin != null && config.firstJoin.messages != null) {
            config.firstJoin.messages = List.copyOf(config.firstJoin.messages);
        }
        if (config.returningJoin != null && config.returningJoin.messages != null) {
            config.returningJoin.messages = List.copyOf(
                    config.returningJoin.messages
            );
        }
    }
}
