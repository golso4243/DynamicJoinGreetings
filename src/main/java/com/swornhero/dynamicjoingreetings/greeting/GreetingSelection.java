package com.swornhero.dynamicjoingreetings.greeting;

import com.swornhero.dynamicjoingreetings.config.DynamicJoinGreetingsConfig;
import com.swornhero.dynamicjoingreetings.theme.MessageMode;
import com.swornhero.dynamicjoingreetings.theme.ThemeResolution;

import java.util.List;

public final class GreetingSelection {
    public final List<DynamicJoinGreetingsConfig.MessageEntry> messages;
    public final DynamicJoinGreetingsConfig.Audience audience;
    public final ThemeResolution themeResolution;
    public final MessageMode messageMode;
    public final boolean suppressed;
    public final String reason;

    public GreetingSelection(
            List<DynamicJoinGreetingsConfig.MessageEntry> messages,
            DynamicJoinGreetingsConfig.Audience audience,
            ThemeResolution themeResolution,
            MessageMode messageMode,
            boolean suppressed,
            String reason
    ) {
        this.messages = List.copyOf(messages);
        this.audience = audience;
        this.themeResolution = themeResolution;
        this.messageMode = messageMode;
        this.suppressed = suppressed;
        this.reason = reason;
    }

    public static GreetingSelection suppressed(
            ThemeResolution resolution,
            String reason
    ) {
        return new GreetingSelection(
                List.of(),
                DynamicJoinGreetingsConfig.Audience.PLAYER,
                resolution,
                MessageMode.REPLACE,
                true,
                reason
        );
    }
}
