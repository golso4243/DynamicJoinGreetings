package com.swornhero.dynamicjoingreetings.theme;

import com.swornhero.dynamicjoingreetings.config.ConfigEngine;
import com.swornhero.dynamicjoingreetings.config.RuntimeSnapshot;
import com.swornhero.dynamicjoingreetings.support.TestSupport;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Path;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ThemeCalendarTest {
    @TempDir
    Path tempDir;

    @Test
    void bundledBoundariesAndHolidaysResolveExpectedWinners() throws Exception {
        Map<String, ThemeDefinition> themes = TestSupport.bundledThemes();
        var settings = ConfigEngine.toThemeSettings(
                com.swornhero.dynamicjoingreetings.config.DynamicJoinGreetingsConfig
                        .createDefault()
                        .themes
        );

        assertWinner(settings, themes, LocalDate.of(2027, 2, 28), "winter");
        assertWinner(settings, themes, LocalDate.of(2028, 2, 29), "winter");
        assertWinner(settings, themes, LocalDate.of(2027, 3, 1), "spring");
        assertWinner(settings, themes, LocalDate.of(2026, 5, 31), "spring");
        assertWinner(settings, themes, LocalDate.of(2026, 6, 1), "summer");
        assertWinner(settings, themes, LocalDate.of(2026, 8, 31), "summer");
        assertWinner(settings, themes, LocalDate.of(2026, 9, 1), "autumn");
        assertWinner(settings, themes, LocalDate.of(2026, 10, 1), "spooky_season");
        assertWinner(settings, themes, LocalDate.of(2026, 10, 30), "spooky_season");
        assertWinner(settings, themes, LocalDate.of(2026, 10, 31), "halloween");
        assertWinner(settings, themes, LocalDate.of(2026, 11, 1), "autumn");
        assertWinner(settings, themes, LocalDate.of(2026, 12, 1), "christmas_season");
        assertWinner(settings, themes, LocalDate.of(2026, 12, 23), "christmas_season");
        assertWinner(settings, themes, LocalDate.of(2026, 12, 24), "christmas_eve");
        assertWinner(settings, themes, LocalDate.of(2026, 12, 25), "christmas_day");
        assertWinner(settings, themes, LocalDate.of(2026, 12, 26), "winter");
        assertWinner(settings, themes, LocalDate.of(2026, 12, 31), "new_years_eve");
        assertWinner(settings, themes, LocalDate.of(2027, 1, 1), "new_years_day");
        assertWinner(settings, themes, LocalDate.of(2027, 1, 2), "winter");
        assertWinner(settings, themes, LocalDate.of(2026, 4, 5), "easter");
        assertWinner(settings, themes, LocalDate.of(2027, 3, 28), "easter");
        assertWinner(settings, themes, LocalDate.of(2026, 11, 26), "thanksgiving");
        assertWinner(settings, themes, LocalDate.of(2027, 11, 25), "thanksgiving");
        assertWinner(settings, themes, LocalDate.of(2026, 2, 14), "valentines_day");
        assertWinner(settings, themes, LocalDate.of(2026, 3, 17), "st_patricks_day");
        assertWinner(settings, themes, LocalDate.of(2026, 7, 4), "independence_day");

        assertNeighbor(settings, themes, LocalDate.of(2026, 2, 13), "winter");
        assertNeighbor(settings, themes, LocalDate.of(2026, 2, 15), "winter");
        assertNeighbor(settings, themes, LocalDate.of(2026, 3, 16), "spring");
        assertNeighbor(settings, themes, LocalDate.of(2026, 3, 18), "spring");
        assertNeighbor(settings, themes, LocalDate.of(2026, 7, 3), "summer");
        assertNeighbor(settings, themes, LocalDate.of(2026, 7, 5), "summer");
        assertFalse(ThemeCalendar.matches(
                themes.get("winter").schedule,
                LocalDate.of(2027, 3, 1)
        ));
    }

    @Test
    void chicagoMidnightSwitchesChristmasEveToChristmasDay() throws Exception {
        ConfigEngine engine = TestSupport.initializedEngine(
                tempDir,
                Clock.fixed(Instant.parse("2026-12-25T05:59:59Z"), ZoneOffset.UTC)
        );
        RuntimeSnapshot snapshot = engine.snapshot();
        ThemeResolution before = ThemeResolver.resolve(
                Instant.parse("2026-12-25T05:59:59Z"),
                snapshot.themeSettings,
                snapshot.themesById,
                snapshot.override
        );
        ThemeResolution after = ThemeResolver.resolve(
                Instant.parse("2026-12-25T06:00:00Z"),
                snapshot.themeSettings,
                snapshot.themesById,
                snapshot.override
        );

        assertEquals("christmas_eve", before.themeId());
        assertEquals("christmas_day", after.themeId());
    }

    @Test
    void dstAndHiddenTransitionsUseLocalDatesAndWinningTheme() throws Exception {
        Map<String, ThemeDefinition> themes = TestSupport.bundledThemes();
        var settings = ConfigEngine.toThemeSettings(
                com.swornhero.dynamicjoingreetings.config.DynamicJoinGreetingsConfig
                        .createDefault()
                        .themes
        );

        ThemeResolution beforeDstEnd = ThemeResolver.resolve(
                Instant.parse("2026-11-01T04:59:59Z"),
                settings,
                themes,
                null
        );
        ThemeResolution afterDstEnd = ThemeResolver.resolve(
                Instant.parse("2026-11-01T06:00:00Z"),
                settings,
                themes,
                null
        );
        assertEquals("halloween", beforeDstEnd.themeId());
        assertEquals("autumn", afterDstEnd.themeId());

        NextThemeCalculator calculator = new NextThemeCalculator();
        var next = calculator.nextChange(
                Instant.parse("2026-12-24T18:00:00Z"),
                settings,
                themes,
                null,
                "hidden"
        );
        assertEquals("christmas_day", next.themeId);
        assertEquals(
                "christmas_eve",
                ThemeResolver.resolveAutoOnDate(
                        LocalDate.of(2026, 12, 24),
                        settings,
                        themes
                ).themeId()
        );
    }

    @Test
    void customOneOffRangeCanSpanNewYear() {
        ThemeSchedule schedule = ThemeSchedule.dateRange(
                LocalDate.of(2026, 12, 30),
                LocalDate.of(2027, 1, 2)
        );
        assertTrue(ThemeCalendar.matches(schedule, LocalDate.of(2026, 12, 31)));
        assertTrue(ThemeCalendar.matches(schedule, LocalDate.of(2027, 1, 1)));
        assertFalse(ThemeCalendar.matches(schedule, LocalDate.of(2027, 1, 3)));
    }

    @Test
    void missingFifthWeekdayDoesNotMatch() {
        ThemeSchedule schedule = ThemeSchedule.nthWeekday(
                2,
                java.time.DayOfWeek.MONDAY,
                5
        );
        assertEquals(
                null,
                ThemeCalendar.nthWeekdayOfMonth(
                        2026,
                        2,
                        java.time.DayOfWeek.MONDAY,
                        5
                )
        );
        assertFalse(ThemeCalendar.matches(schedule, LocalDate.of(2026, 2, 23)));
    }

    @Test
    void dateRangeRejectsReversedDates() {
        try {
            ThemeValidator.parseSchedule(
                    schedule("DATE_RANGE", "2026-12-25", "2026-12-20"),
                    "test"
            );
            throw new AssertionError("Expected reversed DATE_RANGE to fail");
        } catch (IllegalArgumentException expected) {
            assertTrue(expected.getMessage().contains("DATE_RANGE"));
        }
    }

    private static ThemeFile.ScheduleFile schedule(
            String type,
            String start,
            String end
    ) {
        ThemeFile.ScheduleFile file = new ThemeFile.ScheduleFile();
        file.type = type;
        file.start = start;
        file.end = end;
        return file;
    }

    private static void assertWinner(
            ThemeSettings settings,
            Map<String, ThemeDefinition> themes,
            LocalDate date,
            String expected
    ) {
        assertEquals(
                expected,
                ThemeResolver.resolveAutoOnDate(date, settings, themes).themeId()
        );
    }

    private static void assertNeighbor(
            ThemeSettings settings,
            Map<String, ThemeDefinition> themes,
            LocalDate date,
            String expected
    ) {
        assertWinner(settings, themes, date, expected);
    }
}
