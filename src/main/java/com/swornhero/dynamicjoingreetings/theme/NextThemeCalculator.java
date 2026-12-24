package com.swornhero.dynamicjoingreetings.theme;

import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.concurrent.ConcurrentHashMap;

public final class NextThemeCalculator {
    public static final int HORIZON_DAYS = 400;

    private final Map<CacheKey, NextThemeChange> cache = new ConcurrentHashMap<>();

    public void invalidate() {
        cache.clear();
    }

    public NextThemeChange nextChange(
            Instant now,
            ThemeSettings settings,
            Map<String, ThemeDefinition> themes,
            TimedOverride override,
            Object snapshotIdentity
    ) {
        ZoneId zone = settings.timezone;
        LocalDate localDate = now.atZone(zone).toLocalDate();
        boolean overrideValid = override != null && override.activeAt(now);
        CacheKey key = new CacheKey(
                snapshotIdentity,
                localDate,
                overrideValid,
                overrideValid ? override.expiry : null,
                settings.mode,
                settings.manualTheme
        );

        return cache.computeIfAbsent(
                key,
                ignored -> compute(now, settings, themes, override)
        );
    }

    public List<NextThemeChange> upcomingTransitions(
            Instant now,
            ThemeSettings settings,
            Map<String, ThemeDefinition> themes,
            TimedOverride override,
            int limit
    ) {
        List<NextThemeChange> transitions = new ArrayList<>();
        Instant cursor = now;
        ThemeResolution current = ThemeResolver.resolve(
                cursor,
                settings,
                themes,
                override
        );
        String currentWinner = current.themeId();

        Instant horizonEnd = now.plus(HORIZON_DAYS, ChronoUnit.DAYS);
        while (transitions.size() < limit) {
            NextThemeChange next = compute(cursor, settings, themes, override);
            if (!next.known() || next.instant.isAfter(horizonEnd)) {
                break;
            }

            if (!next.themeId.equals(currentWinner) || transitions.isEmpty()) {
                transitions.add(next);
                currentWinner = next.themeId;
            }

            cursor = next.instant;
            if (!cursor.isAfter(now) && transitions.size() > 1) {
                break;
            }
        }

        return List.copyOf(transitions);
    }

    private NextThemeChange compute(
            Instant now,
            ThemeSettings settings,
            Map<String, ThemeDefinition> themes,
            TimedOverride override
    ) {
        ThemeResolution current = ThemeResolver.resolve(
                now,
                settings,
                themes,
                override
        );
        String currentWinner = current.themeId();
        ZoneId zone = settings.timezone;
        ZonedDateTime localNow = now.atZone(zone);

        Instant soonest = null;
        ThemeResolution soonestResolution = null;

        if (override != null && override.activeAt(now)) {
            Instant expiry = override.expiry;
            if (expiry.isAfter(now)) {
                ThemeResolution afterExpiry = ThemeResolver.resolve(
                        expiry,
                        settings,
                        themes,
                        override
                );
                if (!afterExpiry.themeId().equals(currentWinner)) {
                    soonest = expiry;
                    soonestResolution = afterExpiry;
                }
            }
        }

        LocalDate startDate = localNow.toLocalDate();
        for (int offset = 0; offset <= HORIZON_DAYS; offset++) {
            LocalDate date = startDate.plusDays(offset);
            Instant boundary = date.equals(startDate)
                    ? now.plusMillis(1)
                    : date.atStartOfDay(zone).toInstant();

            if (!boundary.isAfter(now)) {
                continue;
            }

            if (soonest != null && !boundary.isBefore(soonest)) {
                break;
            }

            ThemeResolution atBoundary = ThemeResolver.resolve(
                    boundary,
                    settings,
                    themes,
                    override
            );
            if (!atBoundary.themeId().equals(currentWinner)) {
                soonest = findExactChangeInstant(
                        now,
                        boundary,
                        currentWinner,
                        settings,
                        themes,
                        override,
                        zone,
                        date
                );
                soonestResolution = ThemeResolver.resolve(
                        soonest,
                        settings,
                        themes,
                        override
                );
                break;
            }

            Instant endOfDay = date.plusDays(1)
                    .atStartOfDay(zone)
                    .toInstant()
                    .minusMillis(1);
            if (endOfDay.isAfter(boundary)) {
                ThemeResolution laterToday = ThemeResolver.resolve(
                        endOfDay,
                        settings,
                        themes,
                        override
                );
                if (!laterToday.themeId().equals(currentWinner)) {
                    soonest = findExactChangeInstant(
                            now,
                            endOfDay,
                            currentWinner,
                            settings,
                            themes,
                            override,
                            zone,
                            date
                    );
                    soonestResolution = ThemeResolver.resolve(
                            soonest,
                            settings,
                            themes,
                            override
                    );
                    break;
                }
            }
        }

        if (soonest == null || soonestResolution == null) {
            return NextThemeChange.none();
        }

        LocalDate changeDate = soonest.atZone(zone).toLocalDate();
        int daysUntil = (int) ChronoUnit.DAYS.between(
                localNow.toLocalDate(),
                changeDate
        );

        return new NextThemeChange(
                soonestResolution.themeId(),
                soonestResolution.displayName(),
                soonest,
                changeDate,
                daysUntil,
                soonestResolution.reason
        );
    }

    private static Instant findExactChangeInstant(
            Instant now,
            Instant detected,
            String currentWinner,
            ThemeSettings settings,
            Map<String, ThemeDefinition> themes,
            TimedOverride override,
            ZoneId zone,
            LocalDate date
    ) {
        if (override != null
                && override.expiry != null
                && !override.expiry.isAfter(detected)
                && override.expiry.isAfter(now)) {
            ThemeResolution atExpiry = ThemeResolver.resolve(
                    override.expiry,
                    settings,
                    themes,
                    override
            );
            if (!atExpiry.themeId().equals(currentWinner)) {
                return override.expiry;
            }
        }

        Instant startOfDay = date.atStartOfDay(zone).toInstant();
        if (startOfDay.isAfter(now)) {
            ThemeResolution atStart = ThemeResolver.resolve(
                    startOfDay,
                    settings,
                    themes,
                    override
            );
            if (!atStart.themeId().equals(currentWinner)) {
                return startOfDay;
            }
        }

        return detected.isAfter(now) ? detected : now.plusMillis(1);
    }

    private record CacheKey(
            Object snapshotIdentity,
            LocalDate localDate,
            boolean overrideValid,
            Instant overrideExpiry,
            ThemeMode mode,
            String manualTheme
    ) {
        private CacheKey {
            Objects.requireNonNull(localDate, "localDate");
        }
    }
}
