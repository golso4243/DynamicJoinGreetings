package com.swornhero.dynamicjoingreetings.support;

import com.google.gson.Gson;
import com.google.gson.JsonElement;
import com.google.gson.JsonParser;
import com.swornhero.dynamicjoingreetings.config.ConfigEngine;
import com.swornhero.dynamicjoingreetings.config.DynamicJoinGreetingsConfig;
import com.swornhero.dynamicjoingreetings.config.RuntimeSnapshot;
import com.swornhero.dynamicjoingreetings.theme.ClasspathResources;
import com.swornhero.dynamicjoingreetings.theme.ThemeDefinition;
import com.swornhero.dynamicjoingreetings.theme.ThemeIndex;
import com.swornhero.dynamicjoingreetings.theme.ThemeValidator;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Clock;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public final class TestSupport {
    private static final Gson GSON = new Gson();

    private TestSupport() {
    }

    public static Path projectRoot() {
        Path current = Path.of("").toAbsolutePath();
        while (current != null) {
            if (Files.isRegularFile(current.resolve("settings.gradle"))
                    && Files.isRegularFile(current.resolve("build.gradle"))) {
                return current;
            }
            current = current.getParent();
        }
        throw new IllegalStateException("Could not locate the Gradle project root");
    }

    public static JsonElement parse(String json) {
        return JsonParser.parseString(json);
    }

    public static String read(Path path) throws IOException {
        return Files.readString(path, StandardCharsets.UTF_8);
    }

    public static Map<String, ThemeDefinition> bundledThemes() throws IOException {
        Map<String, ThemeDefinition> themes = new LinkedHashMap<>();
        for (String relative : ThemeIndex.load()) {
            String json = ClasspathResources.readUtf8(relative);
            ThemeDefinition theme = ThemeValidator.validate(json, relative, null);
            themes.put(theme.id, theme);
        }
        return themes;
    }

    public static RuntimeSnapshot snapshotFromEngine(ConfigEngine engine) {
        return engine.snapshot();
    }

    public static ConfigEngine initializedEngine(Path temp, Clock clock)
            throws IOException {
        Files.createDirectories(temp);
        ConfigEngine engine = new ConfigEngine(
                temp.resolve("dynamic-join-greetings.json"),
                temp.resolve("dynamic-join-greetings"),
                clock
        );
        if (!engine.initialize()) {
            throw new IllegalStateException("Failed to initialize test engine");
        }
        return engine;
    }

    public static List<String> messageIds(
            List<DynamicJoinGreetingsConfig.MessageEntry> messages
    ) {
        List<String> ids = new ArrayList<>();
        for (DynamicJoinGreetingsConfig.MessageEntry message : messages) {
            ids.add(message.id);
        }
        return ids;
    }

    public static String normalizeGreeting(
            DynamicJoinGreetingsConfig.MessageEntry message
    ) {
        return String.join("\n", message.lines).trim();
    }

    public static Gson gson() {
        return GSON;
    }
}
