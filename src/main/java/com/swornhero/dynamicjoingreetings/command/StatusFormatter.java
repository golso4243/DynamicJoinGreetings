package com.swornhero.dynamicjoingreetings.command;

import com.swornhero.dynamicjoingreetings.config.DynamicJoinGreetingsConfig;
import com.swornhero.dynamicjoingreetings.config.RuntimeSnapshot;
import com.swornhero.dynamicjoingreetings.greeting.GreetingRuntime;
import com.swornhero.dynamicjoingreetings.theme.Diagnostic;
import com.swornhero.dynamicjoingreetings.theme.NextThemeChange;
import com.swornhero.dynamicjoingreetings.theme.ThemeDefinition;
import com.swornhero.dynamicjoingreetings.theme.ThemeResolution;
import com.swornhero.dynamicjoingreetings.theme.ThemeResolver;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZonedDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public final class StatusFormatter {
    public static final int PAGE_SIZE = 12;
    private static final DateTimeFormatter DATE_TIME =
            DateTimeFormatter.ofPattern("MMMM d, yyyy HH:mm:ss z", Locale.ENGLISH);

    private StatusFormatter() {
    }

    public static List<String> status(RuntimeSnapshot snapshot) {
        List<String> lines = new ArrayList<>();
        DynamicJoinGreetingsConfig config = snapshot.config;
        Instant now = GreetingRuntime.resolver().clock().instant();
        ZonedDateTime local = now.atZone(snapshot.themeSettings.timezone);
        ThemeResolution resolution =
                GreetingRuntime.resolver().resolveTheme(snapshot, now);
        NextThemeChange next = GreetingRuntime.resolver().nextChange(snapshot);

        lines.add("Dynamic Join Greetings Status");
        lines.add("Enabled: " + config.enabled);
        lines.add("Greetings active: " + snapshot.greetingsActive);
        if (snapshot.inactiveReason != null) {
            lines.add("Inactive reason: " + snapshot.inactiveReason);
        }
        lines.add("Server name: " + config.serverName);
        lines.add(
                "Delay: " + config.delayTicks
                        + " ticks ("
                        + String.format("%.2f", config.delayTicks / 20.0)
                        + " seconds)"
        );
        lines.add("Selection mode: " + config.selection.mode);
        lines.add(
                "Avoid immediate repeats: "
                        + config.selection.avoidImmediateRepeats
        );
        lines.add(
                "Remember per player: "
                        + config.selection.rememberPerPlayer
        );
        lines.add("First join: " + poolDescription(config.firstJoin));
        lines.add("Returning join: " + poolDescription(config.returningJoin));
        lines.addAll(themeSummary(snapshot, resolution, next, local));
        lines.add("Loaded themes: " + snapshot.themes.size());
        lines.add("Disabled themes: " + snapshot.disabledThemeCount);
        lines.add("Theme errors: " + snapshot.themeErrorCount);
        for (Diagnostic diagnostic : snapshot.diagnostics) {
            lines.add("Diagnostic: " + diagnostic.formatted());
        }
        return lines;
    }

    public static List<String> current(RuntimeSnapshot snapshot) {
        Instant now = GreetingRuntime.resolver().clock().instant();
        ZonedDateTime local = now.atZone(snapshot.themeSettings.timezone);
        ThemeResolution resolution =
                GreetingRuntime.resolver().resolveTheme(snapshot, now);
        NextThemeChange next = GreetingRuntime.resolver().nextChange(snapshot);
        return themeSummary(snapshot, resolution, next, local);
    }

    public static List<String> themeList(RuntimeSnapshot snapshot) {
        List<String> lines = new ArrayList<>();
        lines.add("Loaded themes:");
        Instant now = GreetingRuntime.resolver().clock().instant();
        LocalDate date = now.atZone(snapshot.themeSettings.timezone).toLocalDate();
        for (ThemeDefinition theme : snapshot.themes) {
            String availability = ThemeResolver.unavailableReason(
                    theme,
                    snapshot.themeSettings
            );
            lines.add(
                    theme.id
                            + " | "
                            + theme.displayName
                            + " | "
                            + theme.category
                            + " | priority "
                            + theme.priority
                            + " | enabled="
                            + theme.enabled
                            + " | matchesToday="
                            + ThemeResolver.matchingThemes(
                                    date,
                                    snapshot.themeSettings,
                                    snapshot.themesById
                            ).stream().anyMatch(match -> match.id.equals(theme.id))
                            + (availability == null ? "" : " | " + availability)
            );
        }
        return lines;
    }

    public static List<String> calendar(RuntimeSnapshot snapshot) {
        List<String> lines = new ArrayList<>();
        lines.add("Upcoming effective theme transitions (400-day horizon):");
        Instant now = GreetingRuntime.resolver().clock().instant();
        List<com.swornhero.dynamicjoingreetings.theme.NextThemeChange> upcoming =
                GreetingRuntime.resolver().nextThemeCalculator().upcomingTransitions(
                        now,
                        snapshot.themeSettings,
                        snapshot.themesById,
                        snapshot.override,
                        24
                );
        if (upcoming.isEmpty()) {
            lines.add("None");
            return lines;
        }

        for (var change : upcoming) {
            lines.add(
                    change.localDate
                            + " | "
                            + change.displayName
                            + " ("
                            + change.themeId
                            + ") | in "
                            + change.daysUntil
                            + " day(s) | "
                            + change.reason
            );
        }
        return lines;
    }

    public static List<String> testDate(
            RuntimeSnapshot snapshot,
            LocalDate date
    ) {
        List<String> lines = new ArrayList<>();
        lines.add("Hypothetical AUTO evaluation for " + date);
        lines.add("This view does not change the clock, files, or live theme state.");
        lines.add("Configured mode remains " + snapshot.themeSettings.mode + ".");

        List<ThemeDefinition> matches = ThemeResolver.matchingThemes(
                date,
                snapshot.themeSettings,
                snapshot.themesById
        );
        ThemeResolution winner = ThemeResolver.resolveAutoOnDate(
                date,
                snapshot.themeSettings,
                snapshot.themesById
        );
        lines.add(
                "AUTO winner: "
                        + winner.displayName()
                        + " ("
                        + winner.themeId()
                        + ")"
        );
        if (matches.isEmpty()) {
            lines.add("Competing matches: none; ordinary greetings would be used.");
            return lines;
        }

        lines.add("Competing matches:");
        for (ThemeDefinition match : matches) {
            lines.add(
                    "- "
                            + match.id
                            + " priority "
                            + match.priority
                            + (match.id.equals(winner.themeId()) ? " [winner]" : "")
            );
        }
        if (matches.size() > 1
                && matches.get(0).priority == matches.get(1).priority) {
            lines.add(
                    "Tie-break: equal priority resolved by ascending theme ID."
            );
        }
        return lines;
    }

    public static List<String> page(List<String> lines, int page) {
        if (lines.isEmpty()) {
            return List.of("No output.");
        }

        int totalPages = Math.max(1, (lines.size() + PAGE_SIZE - 1) / PAGE_SIZE);
        int safePage = Math.min(Math.max(page, 1), totalPages);
        int from = (safePage - 1) * PAGE_SIZE;
        int to = Math.min(lines.size(), from + PAGE_SIZE);
        List<String> slice = new ArrayList<>(lines.subList(from, to));
        if (totalPages > 1) {
            slice.add("Page " + safePage + "/" + totalPages);
        }
        return slice;
    }

    private static List<String> themeSummary(
            RuntimeSnapshot snapshot,
            ThemeResolution resolution,
            NextThemeChange next,
            ZonedDateTime local
    ) {
        List<String> lines = new ArrayList<>();
        lines.add("Configured theme mode: " + snapshot.themeSettings.mode);
        lines.add("Effective theme mode: " + resolution.effectiveMode);
        lines.add("Timezone: " + snapshot.themeSettings.timezoneId);
        lines.add("Local date/time: " + DATE_TIME.format(local));
        lines.add("Current theme: " + resolution.displayName() + " (" + resolution.themeId() + ")");
        lines.add(
                "Category: "
                        + (resolution.theme == null
                        ? "DEFAULT"
                        : resolution.theme.category)
        );
        lines.add("Reason: " + resolution.reason);
        lines.add(
                "Priority: "
                        + (resolution.theme == null ? 0 : resolution.theme.priority)
        );
        if (resolution.theme != null) {
            lines.add(
                    "Blend: "
                            + snapshot.themeSettings.effectiveMessageMode(resolution.theme)
                            + " chance="
                            + snapshot.themeSettings.effectiveChance(resolution.theme)
            );
            ThemeDefinition theme = resolution.theme;
            lines.add(
                    "Theme pools: first="
                            + poolSize(theme.firstJoin)
                            + ", returning="
                            + poolSize(theme.returningJoin)
            );
        } else {
            lines.add("Blend: ordinary greetings");
        }
        if (snapshot.override != null) {
            lines.add(
                    "Timed override: "
                            + snapshot.override.themeId
                            + " until "
                            + snapshot.override.expiry
            );
        } else {
            lines.add("Timed override: none");
        }
        if (resolution.overrideIgnored) {
            lines.add("Override ignored: " + resolution.overrideIgnoreReason);
        }
        lines.add(
                "Next change: "
                        + next.displayName
                        + (next.daysUntil == null ? "" : " in " + next.daysUntil + " day(s)")
        );
        return lines;
    }

    private static String poolDescription(
            DynamicJoinGreetingsConfig.MessagePool pool
    ) {
        int messageCount =
                pool.messages == null ? 0 : pool.messages.size();

        return "enabled=" + pool.enabled
                + ", audience=" + pool.audience
                + ", messages=" + messageCount;
    }

    private static int poolSize(
            com.swornhero.dynamicjoingreetings.theme.ThemePool pool
    ) {
        return pool == null ? 0 : pool.messages.size();
    }
}
