package com.swornhero.dynamicjoingreetings.config;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.swornhero.dynamicjoingreetings.theme.MessageMode;
import com.swornhero.dynamicjoingreetings.theme.ThemeMode;

public final class ConfigMigrator {
    private static final Gson GSON = new GsonBuilder()
            .setPrettyPrinting()
            .disableHtmlEscaping()
            .serializeNulls()
            .create();

    private ConfigMigrator() {
    }

    public static JsonObject parseObject(String json) {
        JsonElement element = JsonParser.parseString(json);
        if (element == null || !element.isJsonObject()) {
            throw new IllegalArgumentException(
                    "The configuration must be a JSON object."
            );
        }
        return element.getAsJsonObject();
    }

    public static int readVersion(JsonObject root) {
        if (!root.has("configVersion") || root.get("configVersion").isJsonNull()) {
            throw new IllegalArgumentException(
                    "configVersion is required."
            );
        }

        try {
            return root.get("configVersion").getAsInt();
        } catch (RuntimeException exception) {
            throw new IllegalArgumentException(
                    "configVersion must be an integer.",
                    exception
            );
        }
    }

    public static boolean migrateV1ToV2(JsonObject root) {
        int version = readVersion(root);
        if (version > 2) {
            throw new IllegalArgumentException(
                    "Refusing to downgrade future configVersion: " + version
            );
        }

        if (version == 2) {
            fillMissingThemeDefaults(root, false);
            return false;
        }

        if (version != 1) {
            throw new IllegalArgumentException(
                    "Unsupported configVersion: " + version
            );
        }

        root.addProperty("configVersion", 2);
        fillMissingThemeDefaults(root, true);
        return true;
    }

    public static void fillMissingThemeDefaults(
            JsonObject root,
            boolean upgradeFromV1
    ) {
        JsonObject themes;
        if (!root.has("themes") || !root.get("themes").isJsonObject()) {
            themes = new JsonObject();
            root.add("themes", themes);
        } else {
            themes = root.getAsJsonObject("themes");
        }

        if (upgradeFromV1 || !themes.has("mode") || themes.get("mode").isJsonNull()) {
            themes.addProperty(
                    "mode",
                    upgradeFromV1 ? ThemeMode.OFF.name() : ThemeMode.AUTO.name()
            );
        }

        addDefault(themes, "timezone", "America/Chicago");
        addDefault(themes, "manualTheme", "christmas_day");
        addDefault(themes, "seasonsEnabled", true);
        addDefault(themes, "holidaysEnabled", true);
        addDefault(themes, "customEventsEnabled", true);
        addDefault(themes, "fallbackToDefault", true);
        if (!themes.has("messageMode") || themes.get("messageMode").isJsonNull()) {
            themes.addProperty("messageMode", MessageMode.REPLACE.name());
        }
        if (!themes.has("themedMessageChance")
                || themes.get("themedMessageChance").isJsonNull()) {
            themes.addProperty("themedMessageChance", 0.75);
        }
    }

    public static DynamicJoinGreetingsConfig toConfig(JsonObject root) {
        DynamicJoinGreetingsConfig config =
                GSON.fromJson(root, DynamicJoinGreetingsConfig.class);
        if (config == null) {
            throw new IllegalArgumentException(
                    "The configuration cannot be empty."
            );
        }
        return config;
    }

    public static String toJson(JsonObject root) {
        return GSON.toJson(root);
    }

    public static Gson gson() {
        return GSON;
    }

    private static void addDefault(JsonObject object, String field, String value) {
        if (!object.has(field) || object.get(field).isJsonNull()) {
            object.addProperty(field, value);
        }
    }

    private static void addDefault(JsonObject object, String field, boolean value) {
        if (!object.has(field) || object.get(field).isJsonNull()) {
            object.addProperty(field, value);
        }
    }
}
