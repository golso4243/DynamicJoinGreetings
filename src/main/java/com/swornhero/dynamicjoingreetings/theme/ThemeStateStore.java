package com.swornhero.dynamicjoingreetings.theme;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;

public final class ThemeStateStore {
    private static final Gson GSON = new GsonBuilder()
            .setPrettyPrinting()
            .disableHtmlEscaping()
            .create();

    private final Path stateFile;

    public ThemeStateStore(Path dataDirectory) {
        this.stateFile = dataDirectory.resolve("theme-state.json");
    }

    public Path stateFile() {
        return stateFile;
    }

    public ThemeRuntimeState load() {
        if (Files.notExists(stateFile)) {
            return new ThemeRuntimeState();
        }

        try {
            String json = Files.readString(stateFile, StandardCharsets.UTF_8);
            ThemeRuntimeState state = GSON.fromJson(json, ThemeRuntimeState.class);
            return state == null ? new ThemeRuntimeState() : state;
        } catch (Exception ignored) {
            return new ThemeRuntimeState();
        }
    }

    public void save(ThemeRuntimeState state) throws IOException {
        AtomicFiles.writeUtf8(stateFile, GSON.toJson(state));
    }

    public void clearStaleOverride(ThemeRuntimeState state, Instant now)
            throws IOException {
        TimedOverride override = state.overrideOrNull();
        if (override == null || override.activeAt(now)) {
            return;
        }

        state.overrideThemeId = null;
        state.overrideExpiry = null;
        save(state);
    }
}
