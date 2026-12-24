package com.swornhero.dynamicjoingreetings.theme;

import java.nio.file.Path;

public final class ThemeDefinition {
    public final String id;
    public final String displayName;
    public final boolean enabled;
    public final ThemeCategory category;
    public final int priority;
    public final ThemeSchedule schedule;
    public final MessageMode messageMode;
    public final Double themedMessageChance;
    public final ThemePool firstJoin;
    public final ThemePool returningJoin;
    public final Path sourcePath;
    public final String sourceLabel;

    public ThemeDefinition(
            String id,
            String displayName,
            boolean enabled,
            ThemeCategory category,
            int priority,
            ThemeSchedule schedule,
            MessageMode messageMode,
            Double themedMessageChance,
            ThemePool firstJoin,
            ThemePool returningJoin,
            Path sourcePath,
            String sourceLabel
    ) {
        this.id = id;
        this.displayName = displayName;
        this.enabled = enabled;
        this.category = category;
        this.priority = priority;
        this.schedule = schedule;
        this.messageMode = messageMode;
        this.themedMessageChance = themedMessageChance;
        this.firstJoin = firstJoin;
        this.returningJoin = returningJoin;
        this.sourcePath = sourcePath;
        this.sourceLabel = sourceLabel;
    }

    public ThemePool pool(boolean firstJoinSelected) {
        return firstJoinSelected ? firstJoin : returningJoin;
    }

    public boolean bothPoolsUnavailable() {
        return (firstJoin == null || !firstJoin.available())
                && (returningJoin == null || !returningJoin.available());
    }
}
