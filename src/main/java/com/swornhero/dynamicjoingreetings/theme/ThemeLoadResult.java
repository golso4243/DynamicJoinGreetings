package com.swornhero.dynamicjoingreetings.theme;

import java.util.List;
import java.util.Map;

public final class ThemeLoadResult {
    public final List<ThemeDefinition> themes;
    public final Map<String, ThemeDefinition> byId;
    public final List<Diagnostic> diagnostics;
    public final int disabledCount;
    public final int errorCount;

    public ThemeLoadResult(
            List<ThemeDefinition> themes,
            Map<String, ThemeDefinition> byId,
            List<Diagnostic> diagnostics,
            int disabledCount,
            int errorCount
    ) {
        this.themes = List.copyOf(themes);
        this.byId = Map.copyOf(byId);
        this.diagnostics = List.copyOf(diagnostics);
        this.disabledCount = disabledCount;
        this.errorCount = errorCount;
    }
}
