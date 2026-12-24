package com.swornhero.dynamicjoingreetings.config;

import net.fabricmc.loader.api.FabricLoader;

import java.nio.file.Path;
import java.time.Clock;

public final class ConfigManager {
    private static ConfigEngine engine;

    private ConfigManager() {
    }

    public static synchronized boolean load() {
        return engine().initialize();
    }

    public static synchronized boolean reload() {
        if (engine == null) {
            return load();
        }

        boolean successful = engine.reload();
        return successful;
    }

    public static synchronized RuntimeSnapshot snapshot() {
        return engine().snapshot();
    }

    public static synchronized DynamicJoinGreetingsConfig get() {
        return engine().config();
    }

    public static synchronized ConfigEngine engine() {
        if (engine == null) {
            Path configDir = FabricLoader.getInstance().getConfigDir();
            engine = new ConfigEngine(
                    configDir.resolve("dynamic-join-greetings.json"),
                    configDir.resolve("dynamic-join-greetings"),
                    Clock.systemUTC()
            );
        }
        return engine;
    }

    static synchronized void replaceEngineForTests(ConfigEngine replacement) {
        engine = replacement;
    }
}
