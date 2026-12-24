package com.swornhero.dynamicjoingreetings.theme;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZonedDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;

public final class ThemeResolver {
    private ThemeResolver() {
    }

    public static ThemeResolution resolve(
            Instant instant,
            ThemeSettings settings,
            Map<String, ThemeDefinition> themes,
            TimedOverride override
    ) {
        ZonedDateTime local = instant.atZone(settings.timezone);
        LocalDate date = local.toLocalDate();

        boolean overrideIgnored = false;
        String overrideIgnoreReason = null;
        TimedOverride activeOverride = null;

        if (override != null && override.activeAt(instant)) {
            ThemeDefinition overrideTheme = themes.get(override.themeId);
            String unavailable = unavailableReason(overrideTheme, settings);
            if (unavailable == null) {
                return new ThemeResolution(
                        overrideTheme,
                        "Timed override until " + override.expiry,
                        settings.mode,
                        settings.mode,
                        override,
                        false,
                        null
                );
            }

            overrideIgnored = true;
            overrideIgnoreReason = "Timed override '" + override.themeId
                    + "' is unavailable: " + unavailable;
        }

        return switch (settings.mode) {
            case OFF -> new ThemeResolution(
                    null,
                    "Theme mode is OFF",
                    settings.mode,
                    ThemeMode.OFF,
                    activeOverride,
                    overrideIgnored,
                    overrideIgnoreReason
            );
            case MANUAL -> resolveManual(
                    settings,
                    themes,
                    overrideIgnored,
                    overrideIgnoreReason
            );
            case AUTO -> resolveAuto(
                    date,
                    settings,
                    themes,
                    overrideIgnored,
                    overrideIgnoreReason
            );
        };
    }

    public static ThemeResolution resolveAutoOnDate(
            LocalDate date,
            ThemeSettings settings,
            Map<String, ThemeDefinition> themes
    ) {
        return resolveAuto(date, settings, themes, false, null);
    }

    public static List<ThemeDefinition> matchingThemes(
            LocalDate date,
            ThemeSettings settings,
            Map<String, ThemeDefinition> themes
    ) {
        List<ThemeDefinition> matches = new ArrayList<>();
        for (ThemeDefinition theme : themes.values()) {
            if (unavailableReason(theme, settings) != null) {
                continue;
            }
            if (ThemeCalendar.matches(theme.schedule, date)) {
                matches.add(theme);
            }
        }

        matches.sort(winnerOrder());
        return List.copyOf(matches);
    }

    public static String unavailableReason(
            ThemeDefinition theme,
            ThemeSettings settings
    ) {
        if (theme == null) {
            return "theme is not loaded";
        }
        if (!theme.enabled) {
            return "theme is disabled";
        }
        if (!settings.categoryEnabled(theme.category)) {
            return theme.category + " themes are disabled";
        }
        return null;
    }

    public static Comparator<ThemeDefinition> winnerOrder() {
        return Comparator
                .comparingInt((ThemeDefinition theme) -> theme.priority)
                .reversed()
                .thenComparing(theme -> theme.id);
    }

    private static ThemeResolution resolveManual(
            ThemeSettings settings,
            Map<String, ThemeDefinition> themes,
            boolean overrideIgnored,
            String overrideIgnoreReason
    ) {
        ThemeDefinition selected = settings.manualTheme == null
                ? null
                : themes.get(settings.manualTheme);
        String unavailable = unavailableReason(selected, settings);
        if (unavailable != null) {
            String action = settings.fallbackToDefault
                    ? "using default greetings"
                    : "suppressing greetings because fallbackToDefault is false";
            return new ThemeResolution(
                    null,
                    "Manual theme is unavailable (" + unavailable + "); " + action,
                    settings.mode,
                    ThemeMode.MANUAL,
                    null,
                    overrideIgnored,
                    overrideIgnoreReason
            );
        }

        return new ThemeResolution(
                selected,
                "Manual theme selection",
                settings.mode,
                ThemeMode.MANUAL,
                null,
                overrideIgnored,
                overrideIgnoreReason
        );
    }

    private static ThemeResolution resolveAuto(
            LocalDate date,
            ThemeSettings settings,
            Map<String, ThemeDefinition> themes,
            boolean overrideIgnored,
            String overrideIgnoreReason
    ) {
        List<ThemeDefinition> matches = matchingThemes(date, settings, themes);
        if (matches.isEmpty()) {
            return new ThemeResolution(
                    null,
                    "No scheduled theme matches " + date,
                    settings.mode,
                    ThemeMode.AUTO,
                    null,
                    overrideIgnored,
                    overrideIgnoreReason
            );
        }

        ThemeDefinition winner = matches.getFirst();
        String reason = "AUTO selected " + winner.id
                + " at priority " + winner.priority;
        if (matches.size() > 1) {
            reason += " over " + (matches.size() - 1) + " other match"
                    + (matches.size() == 2 ? "" : "es");
        }

        return new ThemeResolution(
                winner,
                reason,
                settings.mode,
                ThemeMode.AUTO,
                null,
                overrideIgnored,
                overrideIgnoreReason
        );
    }
}
