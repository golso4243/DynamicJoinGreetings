package com.swornhero.dynamicjoingreetings.theme;

import com.swornhero.dynamicjoingreetings.config.DynamicJoinGreetingsConfig;

import java.util.List;

public final class ThemePool {
    public final boolean enabled;
    public final List<DynamicJoinGreetingsConfig.MessageEntry> messages;

    public ThemePool(
            boolean enabled,
            List<DynamicJoinGreetingsConfig.MessageEntry> messages
    ) {
        this.enabled = enabled;
        this.messages = List.copyOf(messages);
    }

    public boolean available() {
        return enabled && !messages.isEmpty();
    }

    public DynamicJoinGreetingsConfig.MessagePool asMessagePool(
            DynamicJoinGreetingsConfig.Audience audience
    ) {
        DynamicJoinGreetingsConfig.MessagePool pool =
                new DynamicJoinGreetingsConfig.MessagePool();
        pool.enabled = enabled;
        pool.audience = audience;
        pool.messages = messages;
        return pool;
    }
}
