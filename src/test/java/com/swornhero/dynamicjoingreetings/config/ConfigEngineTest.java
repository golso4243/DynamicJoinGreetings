package com.swornhero.dynamicjoingreetings.config;

import com.google.gson.JsonObject;
import com.swornhero.dynamicjoingreetings.support.TestSupport;
import com.swornhero.dynamicjoingreetings.theme.ThemeAdminService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ConfigEngineTest {
    @TempDir
    Path tempDir;

    private final Clock clock = Clock.fixed(
            Instant.parse("2026-06-15T12:00:00Z"),
            ZoneOffset.UTC
    );

    @Test
    void freshInstallSeedsThemesAndUsesAuto() throws Exception {
        ConfigEngine engine = TestSupport.initializedEngine(tempDir, clock);
        RuntimeSnapshot snapshot = engine.snapshot();

        assertEquals(2, snapshot.config.configVersion);
        assertEquals("AUTO", snapshot.themeSettings.mode.name());
        assertEquals(16, snapshot.themes.size());
        assertTrue(Files.isDirectory(engine.themeRoot().resolve("custom")));
        assertTrue(Files.exists(
                engine.themeRoot().resolve("seasons/winter.json")
        ));
        assertTrue(Files.exists(
                tempDir.resolve("dynamic-join-greetings/seeded-themes.json")
        ));
    }

    @Test
    void v1CustomizationMigratesOncePreservesUnknownFieldsAndBacksUp()
            throws Exception {
        Path configFile = tempDir.resolve("dynamic-join-greetings.json");
        Files.createDirectories(tempDir);
        String v1 = """
                {
                  "configVersion": 1,
                  "enabled": true,
                  "serverName": "StoneHaven",
                  "delayTicks": 15,
                  "customFlag": "keep-me",
                  "selection": {
                    "mode": "RANDOM",
                    "avoidImmediateRepeats": false,
                    "rememberPerPlayer": false
                  },
                  "firstJoin": {
                    "enabled": true,
                    "audience": "BOTH",
                    "messages": [
                      { "id": "custom_first", "weight": 2.0, "lines": ["Hello {player}"] }
                    ]
                  },
                  "returningJoin": {
                    "enabled": false,
                    "audience": "PLAYER",
                    "messages": []
                  }
                }
                """;
        Files.writeString(configFile, v1, StandardCharsets.UTF_8);

        ConfigEngine engine = new ConfigEngine(
                configFile,
                tempDir.resolve("dynamic-join-greetings"),
                clock
        );
        assertTrue(engine.initialize());

        JsonObject migrated = ConfigMigrator.parseObject(
                Files.readString(configFile, StandardCharsets.UTF_8)
        );
        assertEquals(2, migrated.get("configVersion").getAsInt());
        assertEquals("StoneHaven", migrated.get("serverName").getAsString());
        assertEquals(15, migrated.get("delayTicks").getAsInt());
        assertEquals("keep-me", migrated.get("customFlag").getAsString());
        assertEquals(
                "OFF",
                migrated.getAsJsonObject("themes").get("mode").getAsString()
        );
        assertEquals(
                "BOTH",
                migrated.getAsJsonObject("firstJoin").get("audience").getAsString()
        );
        assertTrue(Files.exists(
                configFile.resolveSibling("dynamic-join-greetings.json.v1.bak")
        ));
        String backup = Files.readString(
                configFile.resolveSibling("dynamic-join-greetings.json.v1.bak"),
                StandardCharsets.UTF_8
        );
        assertTrue(backup.contains("\"configVersion\": 1"));

        String afterFirst = Files.readString(configFile, StandardCharsets.UTF_8);
        assertTrue(engine.initialize());
        assertEquals(
                afterFirst,
                Files.readString(configFile, StandardCharsets.UTF_8)
        );
        assertEquals(
                backup,
                Files.readString(
                        configFile.resolveSibling("dynamic-join-greetings.json.v1.bak"),
                        StandardCharsets.UTF_8
                )
        );
    }

    @Test
    void corruptPrimaryConfigDisablesGreetingsWithoutReplacement()
            throws Exception {
        Path configFile = tempDir.resolve("dynamic-join-greetings.json");
        Files.writeString(configFile, "{not-json", StandardCharsets.UTF_8);

        ConfigEngine engine = new ConfigEngine(
                configFile,
                tempDir.resolve("dynamic-join-greetings"),
                clock
        );
        assertFalse(engine.initialize());
        assertFalse(engine.snapshot().greetingsActive);
        assertEquals(
                "{not-json",
                Files.readString(configFile, StandardCharsets.UTF_8)
        );
    }

    @Test
    void futureVersionIsNotDowngraded() throws Exception {
        Path configFile = tempDir.resolve("dynamic-join-greetings.json");
        Files.writeString(
                configFile,
                "{ \"configVersion\": 9, \"enabled\": true }",
                StandardCharsets.UTF_8
        );
        ConfigEngine engine = new ConfigEngine(
                configFile,
                tempDir.resolve("dynamic-join-greetings"),
                clock
        );
        assertFalse(engine.initialize());
        assertTrue(
                Files.readString(configFile, StandardCharsets.UTF_8)
                        .contains("\"configVersion\": 9")
        );
    }

    @Test
    void deletedThemesStayDeletedAndRejectedReloadKeepsSnapshot()
            throws Exception {
        ConfigEngine engine = TestSupport.initializedEngine(tempDir, clock);
        Path winter = engine.themeRoot().resolve("seasons/winter.json");
        Files.delete(winter);
        assertTrue(engine.reload());
        assertEquals(15, engine.snapshot().themes.size());

        Files.writeString(
                engine.configFile(),
                "{ broken",
                StandardCharsets.UTF_8
        );
        RuntimeSnapshot previous = engine.snapshot();
        assertFalse(engine.reload());
        assertEquals(previous.themes.size(), engine.snapshot().themes.size());
        assertTrue(engine.snapshot().greetingsActive);
    }

    @Test
    void invalidThemeIsIsolatedOnColdStartAndRejectedOnReload()
            throws Exception {
        ConfigEngine engine = TestSupport.initializedEngine(tempDir, clock);
        Path bad = engine.themeRoot().resolve("custom/bad.json");
        Files.writeString(bad, "{ \"id\": \"BAD\" }", StandardCharsets.UTF_8);

        ConfigEngine cold = new ConfigEngine(
                engine.configFile(),
                engine.dataDirectory(),
                clock
        );
        assertTrue(cold.initialize());
        assertTrue(cold.snapshot().themeErrorCount > 0);
        assertEquals(16, cold.snapshot().themes.size());

        assertFalse(engine.reload());
        assertEquals(16, engine.snapshot().themes.size());
    }

    @Test
    void duplicateIdsAreQuarantinedOnColdStart() throws Exception {
        ConfigEngine engine = TestSupport.initializedEngine(tempDir, clock);
        Path duplicate = engine.themeRoot().resolve("custom/winter-copy.json");
        Files.copy(
                engine.themeRoot().resolve("seasons/winter.json"),
                duplicate
        );

        ConfigEngine cold = new ConfigEngine(
                engine.configFile(),
                engine.dataDirectory(),
                clock
        );
        assertTrue(cold.initialize());
        assertFalse(cold.snapshot().themesById.containsKey("winter"));
        assertTrue(cold.snapshot().themeErrorCount > 0);
    }

    @Test
    void staleAdminWriteIsRejected() throws Exception {
        ConfigEngine engine = TestSupport.initializedEngine(tempDir, clock);
        Files.writeString(
                engine.configFile(),
                Files.readString(engine.configFile()) + "\n",
                StandardCharsets.UTF_8
        );
        ThemeAdminService admin = new ThemeAdminService(engine, clock);
        var result = admin.setOff();
        assertFalse(result.success());
        assertTrue(result.message().contains("reload"));
    }

    @Test
    void disableThemePreservesUnknownFields() throws Exception {
        ConfigEngine engine = TestSupport.initializedEngine(tempDir, clock);
        Path halloween = engine.themeRoot().resolve("holidays/halloween.json");
        String original = Files.readString(halloween, StandardCharsets.UTF_8);
        Files.writeString(
                halloween,
                original.replaceFirst("\\{", "{\n  \"note\": \"keep\","),
                StandardCharsets.UTF_8
        );
        assertTrue(engine.reload());

        ThemeAdminService admin = new ThemeAdminService(engine, clock);
        assertTrue(admin.setEnabled("halloween", false).success());
        String updated = Files.readString(halloween, StandardCharsets.UTF_8);
        assertTrue(updated.contains("\"note\": \"keep\""));
        assertTrue(updated.contains("\"enabled\": false"));
    }
}
