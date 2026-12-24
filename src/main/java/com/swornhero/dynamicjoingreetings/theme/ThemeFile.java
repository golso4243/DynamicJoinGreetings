package com.swornhero.dynamicjoingreetings.theme;

import com.swornhero.dynamicjoingreetings.config.DynamicJoinGreetingsConfig;

import java.util.List;

public final class ThemeFile {
    public String id;
    public String displayName;
    public Boolean enabled;
    public ThemeCategory category;
    public Integer priority;
    public ScheduleFile schedule;
    public MessageMode messageMode;
    public Double themedMessageChance;
    public ThemePoolFile firstJoin;
    public ThemePoolFile returningJoin;

    public static final class ScheduleFile {
        public String type;
        public Integer month;
        public Integer day;
        public String start;
        public String end;
        public String weekday;
        public Integer ordinal;
    }

    public static final class ThemePoolFile {
        public Boolean enabled;
        public List<DynamicJoinGreetingsConfig.MessageEntry> messages;
    }
}
