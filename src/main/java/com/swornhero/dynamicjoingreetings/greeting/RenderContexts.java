package com.swornhero.dynamicjoingreetings.greeting;

import com.swornhero.dynamicjoingreetings.config.RuntimeSnapshot;
import com.swornhero.dynamicjoingreetings.message.RenderContext;
import com.swornhero.dynamicjoingreetings.theme.MeteorologicalSeason;
import com.swornhero.dynamicjoingreetings.theme.NextThemeChange;
import com.swornhero.dynamicjoingreetings.theme.ThemeResolution;

import java.time.Instant;
import java.time.ZonedDateTime;
import java.time.format.DateTimeFormatter;
import java.time.format.TextStyle;
import java.util.Locale;

public final class RenderContexts {
    private static final DateTimeFormatter DATE_FORMAT =
            DateTimeFormatter.ofPattern("MMMM d, yyyy", Locale.ENGLISH);

    private RenderContexts() {
    }

    public static RenderContext create(
            RuntimeSnapshot snapshot,
            ThemeResolution resolution,
            NextThemeChange nextChange,
            Instant instant,
            String playerName
    ) {
        ZonedDateTime local = instant.atZone(snapshot.themeSettings.timezone);
        String days = nextChange.daysUntil == null
                ? ""
                : Integer.toString(nextChange.daysUntil);

        return new RenderContext(
                playerName,
                snapshot.config.serverName,
                resolution.displayName(),
                MeteorologicalSeason.northernHemisphere(local.toLocalDate()),
                Integer.toString(local.getYear()),
                local.getMonth().getDisplayName(TextStyle.FULL, Locale.ENGLISH),
                local.getDayOfWeek().getDisplayName(TextStyle.FULL, Locale.ENGLISH),
                DATE_FORMAT.format(local),
                nextChange.displayName,
                days
        );
    }
}
