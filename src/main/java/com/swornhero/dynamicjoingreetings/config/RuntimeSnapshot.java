package com.swornhero.dynamicjoingreetings.config;

import com.swornhero.dynamicjoingreetings.theme.Diagnostic;
import com.swornhero.dynamicjoingreetings.theme.FileFingerprint;
import com.swornhero.dynamicjoingreetings.theme.ThemeDefinition;
import com.swornhero.dynamicjoingreetings.theme.ThemeSettings;
import com.swornhero.dynamicjoingreetings.theme.TimedOverride;

import java.time.ZoneId;
import java.util.List;
import java.util.Map;

public final class RuntimeSnapshot {
    public final DynamicJoinGreetingsConfig config;
    public final ThemeSettings themeSettings;
    public final List<ThemeDefinition> themes;
    public final Map<String, ThemeDefinition> themesById;
    public final List<Diagnostic> diagnostics;
    public final int disabledThemeCount;
    public final int themeErrorCount;
    public final TimedOverride override;
    public final boolean greetingsActive;
    public final String inactiveReason;
    public final FileFingerprint configFingerprint;
    public final Object identity;

    public RuntimeSnapshot(
            DynamicJoinGreetingsConfig config,
            ThemeSettings themeSettings,
            List<ThemeDefinition> themes,
            Map<String, ThemeDefinition> themesById,
            List<Diagnostic> diagnostics,
            int disabledThemeCount,
            int themeErrorCount,
            TimedOverride override,
            boolean greetingsActive,
            String inactiveReason,
            FileFingerprint configFingerprint
    ) {
        this.config = config;
        this.themeSettings = themeSettings;
        this.themes = List.copyOf(themes);
        this.themesById = Map.copyOf(themesById);
        this.diagnostics = List.copyOf(diagnostics);
        this.disabledThemeCount = disabledThemeCount;
        this.themeErrorCount = themeErrorCount;
        this.override = override;
        this.greetingsActive = greetingsActive;
        this.inactiveReason = inactiveReason;
        this.configFingerprint = configFingerprint;
        this.identity = new Object();
    }

    public static RuntimeSnapshot disabled(
            DynamicJoinGreetingsConfig fallback,
            String reason,
            FileFingerprint fingerprint
    ) {
        ThemeSettings settings = new ThemeSettings(
                com.swornhero.dynamicjoingreetings.theme.ThemeMode.OFF,
                ZoneId.of("America/Chicago"),
                "America/Chicago",
                "christmas_day",
                true,
                true,
                true,
                true,
                com.swornhero.dynamicjoingreetings.theme.MessageMode.REPLACE,
                0.75
        );

        DynamicJoinGreetingsConfig config =
                fallback == null
                        ? DynamicJoinGreetingsConfig.createDefault()
                        : fallback;
        config.enabled = false;

        return new RuntimeSnapshot(
                config,
                settings,
                List.of(),
                Map.of(),
                List.of(new Diagnostic(
                        "dynamic-join-greetings.json",
                        "",
                        reason
                )),
                0,
                1,
                null,
                false,
                reason,
                fingerprint
        );
    }

    public ThemeDefinition theme(String id) {
        return id == null ? null : themesById.get(id);
    }
}
