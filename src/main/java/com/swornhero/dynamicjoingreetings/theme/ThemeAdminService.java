package com.swornhero.dynamicjoingreetings.theme;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.swornhero.dynamicjoingreetings.config.ConfigEngine;
import com.swornhero.dynamicjoingreetings.config.ConfigMigrator;
import com.swornhero.dynamicjoingreetings.config.RuntimeSnapshot;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;

public final class ThemeAdminService {
    private final ConfigEngine engine;
    private final Clock clock;

    public ThemeAdminService(ConfigEngine engine, Clock clock) {
        this.engine = engine;
        this.clock = clock;
    }

    public synchronized MutationResult setManual(String themeId) {
        return mutate(() -> {
            RuntimeSnapshot snapshot = requireUsableSnapshot();
            ThemeDefinition theme = requireAvailable(snapshot, themeId);
            JsonObject root = engine.readPrimaryTree();
            ConfigMigrator.fillMissingThemeDefaults(root, false);
            JsonObject themes = root.getAsJsonObject("themes");
            themes.addProperty("mode", ThemeMode.MANUAL.name());
            themes.addProperty("manualTheme", theme.id);
            engine.writePrimaryConfig(root);
            clearOverride();
            engine.rebuildAfterMutation();
            return MutationResult.ok(
                    "Manual theme set to " + theme.displayName + " (" + theme.id + ")."
            );
        });
    }

    public synchronized MutationResult setTemporary(String themeId, String durationRaw) {
        return mutate(() -> {
            RuntimeSnapshot snapshot = requireUsableSnapshot();
            ThemeDefinition theme = requireAvailable(snapshot, themeId);
            Duration duration = DurationParser.parseElapsed(durationRaw);
            Instant expiry = clock.instant().plus(duration);
            engine.requireFreshFiles();
            ThemeRuntimeState state = engine.stateStore().load();
            state.overrideThemeId = theme.id;
            state.overrideExpiry = expiry.toString();
            engine.stateStore().save(state);
            engine.rebuildAfterMutation();
            return MutationResult.ok(
                    "Temporary theme " + theme.displayName
                            + " is active until " + expiry + " UTC."
            );
        });
    }

    public synchronized MutationResult setAuto() {
        return mutate(() -> {
            requireUsableSnapshot();
            JsonObject root = engine.readPrimaryTree();
            ConfigMigrator.fillMissingThemeDefaults(root, false);
            root.getAsJsonObject("themes").addProperty("mode", ThemeMode.AUTO.name());
            engine.writePrimaryConfig(root);
            clearOverride();
            engine.rebuildAfterMutation();
            return MutationResult.ok("Theme mode set to AUTO.");
        });
    }

    public synchronized MutationResult setOff() {
        return mutate(() -> {
            requireUsableSnapshot();
            JsonObject root = engine.readPrimaryTree();
            ConfigMigrator.fillMissingThemeDefaults(root, false);
            root.getAsJsonObject("themes").addProperty("mode", ThemeMode.OFF.name());
            engine.writePrimaryConfig(root);
            clearOverride();
            engine.rebuildAfterMutation();
            return MutationResult.ok(
                    "Theme mode set to OFF. Ordinary greetings remain available."
            );
        });
    }

    public synchronized MutationResult setEnabled(String themeId, boolean enabled) {
        return mutate(() -> {
            RuntimeSnapshot snapshot = requireUsableSnapshot();
            ThemeDefinition theme = snapshot.theme(themeId);
            if (theme == null || theme.sourcePath == null) {
                throw new IllegalArgumentException(
                        "Unknown theme ID: " + themeId
                );
            }

            engine.requireFreshFiles();
            Path path = theme.sourcePath;
            FileFingerprint before = FileFingerprint.of(path);
            String json = Files.readString(path, StandardCharsets.UTF_8);
            JsonObject object = JsonParser.parseString(json).getAsJsonObject();
            object.addProperty("enabled", enabled);
            ThemeValidator.validate(
                    ConfigMigrator.gson().toJson(object),
                    theme.sourceLabel,
                    path
            );

            FileFingerprint current = FileFingerprint.of(path);
            if (!current.matches(before)) {
                throw new IllegalStateException(
                        "Theme file changed on disk. Run /joingreetings reload before making further changes."
                );
            }

            AtomicFiles.writeUtf8(path, ConfigMigrator.toJson(object));
            RuntimeSnapshot rebuilt = engine.rebuildAfterMutation();

            String extra = "";
            if (!enabled
                    && snapshot.themeSettings.manualTheme != null
                    && snapshot.themeSettings.manualTheme.equals(themeId)
                    && snapshot.themeSettings.mode == ThemeMode.MANUAL) {
                extra = " The forced theme was deactivated.";
            }
            if (!enabled
                    && rebuilt.override != null
                    && themeId.equals(rebuilt.override.themeId)) {
                extra += " The temporary override target is now unavailable.";
            }

            return MutationResult.ok(
                    "Theme " + themeId + (enabled ? " enabled." : " disabled.")
                            + extra
            );
        });
    }

    private MutationResult mutate(Mutation mutation) {
        RuntimeSnapshot previous = engine.snapshot();
        try {
            return mutation.run();
        } catch (Exception exception) {
            return MutationResult.failed(
                    exception.getMessage() == null
                            ? "The theme change failed."
                            : exception.getMessage(),
                    previous
            );
        }
    }

    private RuntimeSnapshot requireUsableSnapshot() {
        RuntimeSnapshot snapshot = engine.snapshot();
        if (!snapshot.greetingsActive && snapshot.config.enabled) {
            throw new IllegalStateException(
                    "Configuration is not usable. Repair the files and reload."
            );
        }
        return snapshot;
    }

    private ThemeDefinition requireAvailable(
            RuntimeSnapshot snapshot,
            String themeId
    ) {
        ThemeDefinition theme = snapshot.theme(themeId);
        String reason = ThemeResolver.unavailableReason(
                theme,
                snapshot.themeSettings
        );
        if (reason != null) {
            throw new IllegalArgumentException(
                    "Theme '" + themeId + "' is unavailable: " + reason
            );
        }
        return theme;
    }

    private void clearOverride() throws IOException {
        ThemeRuntimeState state = engine.stateStore().load();
        if (state.overrideThemeId == null && state.overrideExpiry == null) {
            return;
        }
        state.overrideThemeId = null;
        state.overrideExpiry = null;
        engine.stateStore().save(state);
    }

    @FunctionalInterface
    private interface Mutation {
        MutationResult run() throws Exception;
    }

    public record MutationResult(
            boolean success,
            String message,
            RuntimeSnapshot previous
    ) {
        public static MutationResult ok(String message) {
            return new MutationResult(true, message, null);
        }

        public static MutationResult failed(
                String message,
                RuntimeSnapshot previous
        ) {
            return new MutationResult(false, message, previous);
        }
    }
}
