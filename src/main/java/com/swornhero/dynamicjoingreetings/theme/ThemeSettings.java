package com.swornhero.dynamicjoingreetings.theme;

import java.time.ZoneId;

public final class ThemeSettings {
    public final ThemeMode mode;
    public final ZoneId timezone;
    public final String timezoneId;
    public final String manualTheme;
    public final boolean seasonsEnabled;
    public final boolean holidaysEnabled;
    public final boolean customEventsEnabled;
    public final boolean fallbackToDefault;
    public final MessageMode messageMode;
    public final double themedMessageChance;

    public ThemeSettings(
            ThemeMode mode,
            ZoneId timezone,
            String timezoneId,
            String manualTheme,
            boolean seasonsEnabled,
            boolean holidaysEnabled,
            boolean customEventsEnabled,
            boolean fallbackToDefault,
            MessageMode messageMode,
            double themedMessageChance
    ) {
        this.mode = mode;
        this.timezone = timezone;
        this.timezoneId = timezoneId;
        this.manualTheme = manualTheme;
        this.seasonsEnabled = seasonsEnabled;
        this.holidaysEnabled = holidaysEnabled;
        this.customEventsEnabled = customEventsEnabled;
        this.fallbackToDefault = fallbackToDefault;
        this.messageMode = messageMode;
        this.themedMessageChance = themedMessageChance;
    }

    public boolean categoryEnabled(ThemeCategory category) {
        return switch (category) {
            case SEASON -> seasonsEnabled;
            case HOLIDAY -> holidaysEnabled;
            case CUSTOM -> customEventsEnabled;
        };
    }

    public MessageMode effectiveMessageMode(ThemeDefinition theme) {
        if (theme != null && theme.messageMode != null) {
            return theme.messageMode;
        }
        return messageMode;
    }

    public double effectiveChance(ThemeDefinition theme) {
        if (theme != null && theme.themedMessageChance != null) {
            return theme.themedMessageChance;
        }
        return themedMessageChance;
    }
}
