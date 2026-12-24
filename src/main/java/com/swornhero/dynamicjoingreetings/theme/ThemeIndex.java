package com.swornhero.dynamicjoingreetings.theme;

import com.google.gson.Gson;
import com.google.gson.reflect.TypeToken;

import java.io.IOException;
import java.lang.reflect.Type;
import java.util.ArrayList;
import java.util.List;

public final class ThemeIndex {
    public static final String RESOURCE_PATH = "theme-index.json";
    private static final Type LIST_TYPE = new TypeToken<List<String>>() {
    }.getType();

    private ThemeIndex() {
    }

    public static List<String> load() throws IOException {
        return parse(ClasspathResources.readUtf8(RESOURCE_PATH));
    }

    public static List<String> parse(String json) {
        List<String> entries = new Gson().fromJson(json, LIST_TYPE);
        if (entries == null || entries.isEmpty()) {
            throw new IllegalArgumentException(
                    "theme-index.json must list bundled theme files."
            );
        }

        List<String> normalized = new ArrayList<>();
        for (String entry : entries) {
            if (entry == null || entry.isBlank()) {
                throw new IllegalArgumentException(
                        "theme-index.json contains an empty path."
                );
            }

            String path = entry.replace('\\', '/');
            if (path.startsWith("/") || path.contains("..")) {
                throw new IllegalArgumentException(
                        "theme-index.json contains an unsafe path: " + entry
                );
            }

            normalized.add(path);
        }

        return List.copyOf(normalized);
    }
}
