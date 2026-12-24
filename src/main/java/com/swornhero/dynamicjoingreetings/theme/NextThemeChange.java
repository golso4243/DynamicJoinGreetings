package com.swornhero.dynamicjoingreetings.theme;

import java.time.Instant;
import java.time.LocalDate;

public final class NextThemeChange {
    public final String themeId;
    public final String displayName;
    public final Instant instant;
    public final LocalDate localDate;
    public final Integer daysUntil;
    public final String reason;

    public NextThemeChange(
            String themeId,
            String displayName,
            Instant instant,
            LocalDate localDate,
            Integer daysUntil,
            String reason
    ) {
        this.themeId = themeId;
        this.displayName = displayName;
        this.instant = instant;
        this.localDate = localDate;
        this.daysUntil = daysUntil;
        this.reason = reason;
    }

    public static NextThemeChange none() {
        return new NextThemeChange(
                "None",
                "None",
                null,
                null,
                null,
                "No theme transition is known within the calendar horizon."
        );
    }

    public boolean known() {
        return instant != null;
    }
}
