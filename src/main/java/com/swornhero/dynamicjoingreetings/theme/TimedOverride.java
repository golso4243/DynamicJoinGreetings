package com.swornhero.dynamicjoingreetings.theme;

import java.time.Instant;

public final class TimedOverride {
    public final String themeId;
    public final Instant expiry;

    public TimedOverride(String themeId, Instant expiry) {
        this.themeId = themeId;
        this.expiry = expiry;
    }

    public boolean activeAt(Instant now) {
        return themeId != null
                && !themeId.isBlank()
                && expiry != null
                && now.isBefore(expiry);
    }
}
