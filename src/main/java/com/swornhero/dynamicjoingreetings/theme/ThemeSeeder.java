package com.swornhero.dynamicjoingreetings.theme;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.reflect.TypeToken;

import java.io.IOException;
import java.lang.reflect.Type;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

public final class ThemeSeeder {
    private static final Gson GSON = new GsonBuilder()
            .setPrettyPrinting()
            .disableHtmlEscaping()
            .create();
    private static final Type STRING_SET = new TypeToken<Set<String>>() {
    }.getType();

    private ThemeSeeder() {
    }

    public static void seed(
            Path dataDirectory,
            Path themeRoot,
            List<String> index
    ) throws IOException {
        Files.createDirectories(themeRoot.resolve("seasons"));
        Files.createDirectories(themeRoot.resolve("holidays"));
        Files.createDirectories(themeRoot.resolve("custom"));

        Path stateFile = dataDirectory.resolve("seeded-themes.json");
        Set<String> previouslySeeded = readSeeded(stateFile);
        Set<String> updated = new LinkedHashSet<>(previouslySeeded);

        for (String relative : index) {
            Path normalizedRoot = themeRoot.toAbsolutePath().normalize();
            Path destination = dataDirectory.toAbsolutePath()
                    .normalize()
                    .resolve(relative)
                    .normalize();
            if (!destination.startsWith(normalizedRoot)) {
                throw new IOException(
                        "Refusing to seed theme outside the theme root: " + relative
                );
            }

            if (previouslySeeded.contains(relative)) {
                continue;
            }

            if (Files.exists(destination)) {
                updated.add(relative);
                continue;
            }

            Files.createDirectories(destination.getParent());
            AtomicFiles.writeBytes(
                    destination,
                    ClasspathResources.readBytes(relative)
            );
            updated.add(relative);
        }

        writeSeeded(stateFile, updated);
    }

    private static Set<String> readSeeded(Path stateFile) throws IOException {
        if (Files.notExists(stateFile)) {
            return new LinkedHashSet<>();
        }

        String json = Files.readString(stateFile, StandardCharsets.UTF_8);
        Set<String> parsed = GSON.fromJson(json, STRING_SET);
        if (parsed == null) {
            return new LinkedHashSet<>();
        }

        return new LinkedHashSet<>(parsed);
    }

    private static void writeSeeded(Path stateFile, Set<String> seeded)
            throws IOException {
        AtomicFiles.writeUtf8(stateFile, GSON.toJson(new ArrayList<>(seeded)));
    }
}
