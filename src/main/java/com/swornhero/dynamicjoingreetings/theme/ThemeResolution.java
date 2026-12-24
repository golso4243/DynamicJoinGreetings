package com.swornhero.dynamicjoingreetings.theme;

public final class ThemeResolution {
    public static final String DEFAULT_ID = "default";
    public static final String DEFAULT_NAME = "Default";

    public final ThemeDefinition theme;
    public final String reason;
    public final ThemeMode configuredMode;
    public final ThemeMode effectiveMode;
    public final TimedOverride activeOverride;
    public final boolean overrideIgnored;
    public final String overrideIgnoreReason;

    public ThemeResolution(
            ThemeDefinition theme,
            String reason,
            ThemeMode configuredMode,
            ThemeMode effectiveMode,
            TimedOverride activeOverride,
            boolean overrideIgnored,
            String overrideIgnoreReason
    ) {
        this.theme = theme;
        this.reason = reason;
        this.configuredMode = configuredMode;
        this.effectiveMode = effectiveMode;
        this.activeOverride = activeOverride;
        this.overrideIgnored = overrideIgnored;
        this.overrideIgnoreReason = overrideIgnoreReason;
    }

    public String themeId() {
        return theme == null ? DEFAULT_ID : theme.id;
    }

    public String displayName() {
        return theme == null ? DEFAULT_NAME : theme.displayName;
    }

    public boolean usesDefault() {
        return theme == null;
    }
}
