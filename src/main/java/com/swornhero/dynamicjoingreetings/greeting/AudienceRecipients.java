package com.swornhero.dynamicjoingreetings.greeting;

import com.swornhero.dynamicjoingreetings.config.DynamicJoinGreetingsConfig;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

public final class AudienceRecipients {
    private AudienceRecipients() {
    }

    public static List<UUID> recipients(
            DynamicJoinGreetingsConfig.Audience audience,
            UUID joiningPlayer,
            List<UUID> onlinePlayers
    ) {
        List<UUID> recipients = new ArrayList<>();
        switch (audience) {
            case PLAYER -> recipients.add(joiningPlayer);
            case BROADCAST -> {
                for (UUID player : onlinePlayers) {
                    if (!player.equals(joiningPlayer)) {
                        recipients.add(player);
                    }
                }
            }
            case BOTH -> recipients.addAll(onlinePlayers);
        }
        return List.copyOf(recipients);
    }
}
