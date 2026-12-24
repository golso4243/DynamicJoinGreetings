package com.swornhero.dynamicjoingreetings.message;

import eu.pb4.placeholders.api.ParserContext;
import eu.pb4.placeholders.api.parsers.NodeParser;
import net.minecraft.network.chat.Component;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public final class MessageRenderer {
    private static final NodeParser MESSAGE_PARSER =
            NodeParser.builder()
                    .simplifiedTextFormat()
                    .build();

    private static final Pattern PLACEHOLDER_PATTERN = Pattern.compile(
            "\\{(player|server|theme|season|year|month|day|date|next_theme|days_until_next_theme)\\}"
    );

    private MessageRenderer() {
    }

    public static Component render(
            String template,
            String playerName,
            String serverName
    ) {
        return render(template, RenderContext.simple(playerName, serverName));
    }

    public static Component render(String template, RenderContext context) {
        Objects.requireNonNull(template, "template");
        Objects.requireNonNull(context, "context");

        String preparedTemplate = prepareTemplate(template, context);

        return MESSAGE_PARSER.parseComponent(
                preparedTemplate,
                ParserContext.of()
        );
    }

    public static void validate(String template) {
        Objects.requireNonNull(template, "template");

        String preparedTemplate = prepareTemplate(
                template,
                RenderContext.simple("Player", "Minecraft Server")
        );

        /*
         * Parse the node structure without converting it into a native
         * Component. Component conversion requires an active Fabric launcher,
         * which is available in-game but not during ordinary unit tests.
         */
        MESSAGE_PARSER.parseNode(preparedTemplate);
    }

    public static String prepareTemplate(
            String template,
            RenderContext context
    ) {
        Map<String, String> values = new LinkedHashMap<>();
        values.put("player", escapeLiteral(context.player));
        values.put("server", escapeLiteral(context.server));
        values.put("theme", escapeLiteral(context.theme));
        values.put("season", escapeLiteral(context.season));
        values.put("year", escapeLiteral(context.year));
        values.put("month", escapeLiteral(context.month));
        values.put("day", escapeLiteral(context.day));
        values.put("date", escapeLiteral(context.date));
        values.put("next_theme", escapeLiteral(context.nextTheme));
        values.put(
                "days_until_next_theme",
                escapeLiteral(context.daysUntilNextTheme)
        );

        Matcher matcher = PLACEHOLDER_PATTERN.matcher(template);
        StringBuilder prepared = new StringBuilder();
        while (matcher.find()) {
            String replacement = values.get(matcher.group(1));
            matcher.appendReplacement(
                    prepared,
                    Matcher.quoteReplacement(replacement)
            );
        }
        matcher.appendTail(prepared);
        return prepared.toString();
    }

    private static String escapeLiteral(String value) {
        String safe = value == null ? "" : value;
        return safe
                .replace("\\", "\\\\")
                .replace("<", "\\<");
    }
}
