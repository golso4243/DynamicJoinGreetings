package com.swornhero.dynamicjoingreetings.theme;

public final class ThemeRuntimeState {
    public ThemeMode mode;
    public String manualTheme;
    public String overrideThemeId;
    public String overrideExpiry;

    public TimedOverride overrideOrNull() {
        if (overrideThemeId == null
                || overrideThemeId.isBlank()
                || overrideExpiry == null
                || overrideExpiry.isBlank()) {
            return null;
        }

        try {
            return new TimedOverride(
                    overrideThemeId,
                    java.time.Instant.parse(overrideExpiry)
            );
        } catch (RuntimeException ignored) {
            return null;
        }
    }
}
