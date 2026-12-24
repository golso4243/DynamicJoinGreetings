package com.swornhero.dynamicjoingreetings.message;

public final class RenderContext {
    public final String player;
    public final String server;
    public final String theme;
    public final String season;
    public final String year;
    public final String month;
    public final String day;
    public final String date;
    public final String nextTheme;
    public final String daysUntilNextTheme;

    public RenderContext(
            String player,
            String server,
            String theme,
            String season,
            String year,
            String month,
            String day,
            String date,
            String nextTheme,
            String daysUntilNextTheme
    ) {
        this.player = player;
        this.server = server;
        this.theme = theme;
        this.season = season;
        this.year = year;
        this.month = month;
        this.day = day;
        this.date = date;
        this.nextTheme = nextTheme;
        this.daysUntilNextTheme = daysUntilNextTheme;
    }

    public static RenderContext simple(String player, String server) {
        return new RenderContext(
                player,
                server,
                "Default",
                "Winter",
                "2026",
                "December",
                "Thursday",
                "December 24, 2026",
                "None",
                ""
        );
    }
}
