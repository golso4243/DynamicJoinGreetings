package com.swornhero.dynamicjoingreetings.config;

import com.swornhero.dynamicjoingreetings.message.MessageRenderer;
import com.swornhero.dynamicjoingreetings.theme.ThemeValidator;

import java.time.DateTimeException;
import java.time.ZoneId;
import java.util.HashSet;
import java.util.Set;

public final class ConfigValidator {
    private ConfigValidator() {
    }

    public static void validate(DynamicJoinGreetingsConfig config) {
        if (config == null) {
            throw new IllegalArgumentException(
                    "The configuration cannot be empty."
            );
        }

        if (config.configVersion != 2) {
            throw new IllegalArgumentException(
                    "Unsupported configVersion: " + config.configVersion
            );
        }

        if (config.serverName == null || config.serverName.isBlank()) {
            throw new IllegalArgumentException(
                    "serverName cannot be empty."
            );
        }

        if (config.delayTicks < 0 || config.delayTicks > 1200) {
            throw new IllegalArgumentException(
                    "delayTicks must be between 0 and 1200."
            );
        }

        if (config.selection == null || config.selection.mode == null) {
            throw new IllegalArgumentException(
                    "selection and selection.mode are required."
            );
        }

        validatePool("firstJoin", config.firstJoin);
        validatePool("returningJoin", config.returningJoin);
        validateThemes(config.themes);
    }

    public static void validatePool(
            String poolName,
            DynamicJoinGreetingsConfig.MessagePool pool
    ) {
        if (pool == null) {
            throw new IllegalArgumentException(
                    poolName + " cannot be missing."
            );
        }

        if (pool.audience == null) {
            throw new IllegalArgumentException(
                    poolName + ".audience cannot be missing."
            );
        }

        if (pool.messages == null) {
            throw new IllegalArgumentException(
                    poolName + ".messages cannot be missing."
            );
        }

        if (pool.enabled && pool.messages.isEmpty()) {
            throw new IllegalArgumentException(
                    poolName + " is enabled but has no messages."
            );
        }

        Set<String> messageIds = new HashSet<>();

        for (DynamicJoinGreetingsConfig.MessageEntry message : pool.messages) {
            if (message == null) {
                throw new IllegalArgumentException(
                        poolName + " contains an empty message entry."
                );
            }

            if (message.id == null || message.id.isBlank()) {
                throw new IllegalArgumentException(
                        poolName + " contains a message without an ID."
                );
            }

            if (!messageIds.add(message.id)) {
                throw new IllegalArgumentException(
                        poolName + " contains duplicate message ID: "
                                + message.id
                );
            }

            if (!Double.isFinite(message.weight) || message.weight <= 0) {
                throw new IllegalArgumentException(
                        poolName + "." + message.id
                                + ".weight must be greater than zero."
                );
            }

            if (message.lines == null || message.lines.isEmpty()) {
                throw new IllegalArgumentException(
                        poolName + "." + message.id
                                + " must contain at least one line."
                );
            }

            for (int lineIndex = 0;
                 lineIndex < message.lines.size();
                 lineIndex++) {
                String line = message.lines.get(lineIndex);

                if (line == null || line.isBlank()) {
                    throw new IllegalArgumentException(
                            poolName + "." + message.id
                                    + " contains a blank line."
                    );
                }

                try {
                    MessageRenderer.validate(line);
                } catch (RuntimeException exception) {
                    throw new IllegalArgumentException(
                            poolName + "." + message.id
                                    + ".lines[" + lineIndex + "]"
                                    + " contains invalid message formatting: "
                                    + exception.getMessage(),
                            exception
                    );
                }
            }
        }
    }

    public static void validateThemes(
            DynamicJoinGreetingsConfig.ThemesSettings themes
    ) {
        if (themes == null) {
            throw new IllegalArgumentException(
                    "themes cannot be missing."
            );
        }

        if (themes.mode == null) {
            throw new IllegalArgumentException(
                    "themes.mode must be AUTO, MANUAL, or OFF."
            );
        }

        if (themes.timezone == null || themes.timezone.isBlank()) {
            throw new IllegalArgumentException(
                    "themes.timezone cannot be empty."
            );
        }

        try {
            ZoneId.of(themes.timezone);
        } catch (DateTimeException exception) {
            throw new IllegalArgumentException(
                    "themes.timezone is not a valid ZoneId: " + themes.timezone,
                    exception
            );
        }

        if (themes.manualTheme != null
                && !themes.manualTheme.isBlank()
                && !themes.manualTheme.matches("[a-z0-9_-]+")) {
            throw new IllegalArgumentException(
                    "themes.manualTheme must match [a-z0-9_-]+."
            );
        }

        if (themes.messageMode == null) {
            throw new IllegalArgumentException(
                    "themes.messageMode must be REPLACE, MIX, or APPEND."
            );
        }

        if (!Double.isFinite(themes.themedMessageChance)
                || themes.themedMessageChance < 0.0
                || themes.themedMessageChance > 1.0) {
            throw new IllegalArgumentException(
                    "themes.themedMessageChance must be a finite value between 0 and 1."
            );
        }
    }

    public static void validateThemeMessages(
            String poolName,
            java.util.List<DynamicJoinGreetingsConfig.MessageEntry> messages
    ) {
        ThemeValidator.validateMessages(poolName, messages);
    }
}
