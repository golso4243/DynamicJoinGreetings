package com.swornhero.dynamicjoingreetings.theme;

import com.swornhero.dynamicjoingreetings.config.ConfigEngine;
import com.swornhero.dynamicjoingreetings.config.DynamicJoinGreetingsConfig;
import com.swornhero.dynamicjoingreetings.config.RuntimeSnapshot;
import com.swornhero.dynamicjoingreetings.support.TestSupport;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.LinkedHashMap;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ThemeResolverTest {
    @TempDir
    Path tempDir;

    @Test
    void tiesBreakByAscendingIdAndCustomPriorityWins() throws Exception {
        Map<String, ThemeDefinition> themes = new LinkedHashMap<>(
                TestSupport.bundledThemes()
        );
        ThemeSettings settings = defaultSettings();

        ThemeDefinition alpha = custom("alpha_event", 100, "2026-12-25");
        ThemeDefinition beta = custom("beta_event", 100, "2026-12-25");
        themes.put(alpha.id, alpha);
        themes.put(beta.id, beta);
        assertEquals(
                "alpha_event",
                ThemeResolver.resolveAutoOnDate(
                        LocalDate.of(2026, 12, 25),
                        settings,
                        themes
                ).themeId()
        );

        ThemeDefinition custom = custom("stonehaven_yuletide", 200, "2026-12-25");
        themes.put(custom.id, custom);
        assertEquals(
                "stonehaven_yuletide",
                ThemeResolver.resolveAutoOnDate(
                        LocalDate.of(2026, 12, 25),
                        settings,
                        themes
                ).themeId()
        );
    }

    @Test
    void disabledCategoriesAndOffModeUseDefault() throws Exception {
        Map<String, ThemeDefinition> themes = TestSupport.bundledThemes();
        ThemeSettings holidaysOff = new ThemeSettings(
                ThemeMode.AUTO,
                defaultSettings().timezone,
                defaultSettings().timezoneId,
                "christmas_day",
                true,
                false,
                true,
                true,
                MessageMode.REPLACE,
                0.75
        );
        assertEquals(
                "winter",
                ThemeResolver.resolveAutoOnDate(
                        LocalDate.of(2026, 12, 25),
                        holidaysOff,
                        themes
                ).themeId()
        );

        ThemeSettings off = new ThemeSettings(
                ThemeMode.OFF,
                defaultSettings().timezone,
                defaultSettings().timezoneId,
                "christmas_day",
                true,
                true,
                true,
                true,
                MessageMode.REPLACE,
                0.75
        );
        assertTrue(
                ThemeResolver.resolve(
                        Instant.parse("2026-12-25T18:00:00Z"),
                        off,
                        themes,
                        null
                ).usesDefault()
        );

        ThemeSettings manualMissing = new ThemeSettings(
                ThemeMode.MANUAL,
                defaultSettings().timezone,
                defaultSettings().timezoneId,
                "missing_theme",
                true,
                true,
                true,
                false,
                MessageMode.REPLACE,
                0.75
        );
        ThemeResolution unavailable = ThemeResolver.resolve(
                Instant.parse("2026-06-15T18:00:00Z"),
                manualMissing,
                themes,
                null
        );
        assertTrue(unavailable.usesDefault());
        assertTrue(unavailable.reason.contains("fallbackToDefault is false"));
    }

    @Test
    void timedOverrideWinsEvenWhenModeIsOffAndExpiresExactly() throws Exception {
        Map<String, ThemeDefinition> themes = TestSupport.bundledThemes();
        ThemeSettings off = new ThemeSettings(
                ThemeMode.OFF,
                defaultSettings().timezone,
                defaultSettings().timezoneId,
                "christmas_day",
                true,
                true,
                true,
                true,
                MessageMode.REPLACE,
                0.75
        );
        TimedOverride override = new TimedOverride(
                "halloween",
                Instant.parse("2026-10-31T18:00:00Z")
        );

        ThemeResolution during = ThemeResolver.resolve(
                Instant.parse("2026-10-31T17:59:59Z"),
                off,
                themes,
                override
        );
        ThemeResolution expired = ThemeResolver.resolve(
                Instant.parse("2026-10-31T18:00:00Z"),
                off,
                themes,
                override
        );

        assertEquals("halloween", during.themeId());
        assertTrue(expired.usesDefault());
        assertFalse(override.activeAt(Instant.parse("2026-10-31T18:00:00Z")));
    }

    @Test
    void nextThemeIgnoresHiddenStartsAndReportsReturnToDefault() throws Exception {
        Map<String, ThemeDefinition> themes = TestSupport.bundledThemes();
        ThemeSettings settings = defaultSettings();
        NextThemeCalculator calculator = new NextThemeCalculator();

        NextThemeChange next = calculator.nextChange(
                Instant.parse("2026-12-24T18:00:00Z"),
                settings,
                themes,
                null,
                "snapshot"
        );
        assertEquals("christmas_day", next.themeId);
        assertEquals(1, next.daysUntil);

        NextThemeChange afterChristmas = calculator.nextChange(
                Instant.parse("2026-12-25T18:00:00Z"),
                settings,
                themes,
                null,
                "snapshot-2"
        );
        assertEquals("winter", afterChristmas.themeId);
    }

    @Test
    void durationParserRejectsInvalidValues() {
        org.junit.jupiter.api.Assertions.assertThrows(
                IllegalArgumentException.class,
                () -> DurationParser.parseElapsed("0m")
        );
        org.junit.jupiter.api.Assertions.assertThrows(
                IllegalArgumentException.class,
                () -> DurationParser.parseElapsed("-2h")
        );
        org.junit.jupiter.api.Assertions.assertThrows(
                IllegalArgumentException.class,
                () -> DurationParser.parseElapsed("soon")
        );
        org.junit.jupiter.api.Assertions.assertThrows(
                IllegalArgumentException.class,
                () -> DurationParser.parseElapsed("999999999999999999d")
        );
        assertEquals(30, DurationParser.parseElapsed("30m").toMinutes());
    }

    @Test
    void overridePersistsAcrossEngineRestartUntilExpiry() throws Exception {
        Clock clock = Clock.fixed(
                Instant.parse("2026-06-01T12:00:00Z"),
                ZoneOffset.UTC
        );
        ConfigEngine engine = TestSupport.initializedEngine(tempDir, clock);
        ThemeAdminService admin = new ThemeAdminService(engine, clock);
        assertTrue(admin.setTemporary("halloween", "2h").success());

        ConfigEngine restarted = new ConfigEngine(
                tempDir.resolve("dynamic-join-greetings.json"),
                tempDir.resolve("dynamic-join-greetings"),
                clock
        );
        assertTrue(restarted.initialize());
        RuntimeSnapshot snapshot = restarted.snapshot();
        ThemeResolution resolution = ThemeResolver.resolve(
                clock.instant(),
                snapshot.themeSettings,
                snapshot.themesById,
                snapshot.override
        );
        assertEquals("halloween", resolution.themeId());

        Clock later = Clock.fixed(
                Instant.parse("2026-06-01T14:00:00Z"),
                ZoneOffset.UTC
        );
        ConfigEngine afterExpiry = new ConfigEngine(
                tempDir.resolve("dynamic-join-greetings.json"),
                tempDir.resolve("dynamic-join-greetings"),
                later
        );
        assertTrue(afterExpiry.initialize());
        ThemeResolution expired = ThemeResolver.resolve(
                later.instant(),
                afterExpiry.snapshot().themeSettings,
                afterExpiry.snapshot().themesById,
                afterExpiry.snapshot().override
        );
        assertEquals("summer", expired.themeId());
    }

    @Test
    void autoOffAndPermanentSetCancelOverrides() throws Exception {
        Clock clock = Clock.fixed(
                Instant.parse("2026-06-01T12:00:00Z"),
                ZoneOffset.UTC
        );
        ConfigEngine engine = TestSupport.initializedEngine(tempDir, clock);
        ThemeAdminService admin = new ThemeAdminService(engine, clock);
        assertTrue(admin.setTemporary("halloween", "6h").success());
        assertTrue(admin.setAuto().success());
        assertEquals(null, engine.snapshot().override);

        assertTrue(admin.setTemporary("halloween", "6h").success());
        assertTrue(admin.setOff().success());
        assertEquals(null, engine.snapshot().override);

        assertTrue(admin.setTemporary("halloween", "6h").success());
        assertTrue(admin.setManual("christmas_day").success());
        assertEquals(null, engine.snapshot().override);
        assertEquals("christmas_day", engine.snapshot().themeSettings.manualTheme);
    }

    private static ThemeSettings defaultSettings() {
        DynamicJoinGreetingsConfig config =
                DynamicJoinGreetingsConfig.createDefault();
        return ConfigEngine.toThemeSettings(config.themes);
    }

    private static ThemeDefinition custom(
            String id,
            int priority,
            String date
    ) {
        ThemePool pool = new ThemePool(
                true,
                java.util.List.of(
                        new DynamicJoinGreetingsConfig.MessageEntry(
                                id + "_msg",
                                1.0,
                                java.util.List.of("Hello {player}")
                        )
                )
        );
        LocalDate localDate = LocalDate.parse(date);
        return new ThemeDefinition(
                id,
                id,
                true,
                ThemeCategory.CUSTOM,
                priority,
                ThemeSchedule.dateRange(localDate, localDate),
                MessageMode.REPLACE,
                1.0,
                pool,
                pool,
                null,
                id
        );
    }
}
