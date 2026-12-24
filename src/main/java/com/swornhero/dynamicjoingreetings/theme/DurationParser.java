package com.swornhero.dynamicjoingreetings.theme;

import java.time.Duration;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public final class DurationParser {
    private static final Pattern DURATION_PATTERN =
            Pattern.compile("^([0-9]+)([smhd])$", Pattern.CASE_INSENSITIVE);

    private DurationParser() {
    }

    public static Duration parseElapsed(String raw) {
        if (raw == null || raw.isBlank()) {
            throw new IllegalArgumentException(
                    "Duration is required. Examples: 30m, 6h, 2d."
            );
        }

        Matcher matcher = DURATION_PATTERN.matcher(raw.trim());
        if (!matcher.matches()) {
            throw new IllegalArgumentException(
                    "Malformed duration '" + raw
                            + "'. Use a positive elapsed time such as 30m, 6h, or 2d."
            );
        }

        long amount;
        try {
            amount = Long.parseLong(matcher.group(1));
        } catch (NumberFormatException exception) {
            throw new IllegalArgumentException(
                    "Duration '" + raw + "' overflows the supported range.",
                    exception
            );
        }

        if (amount <= 0) {
            throw new IllegalArgumentException(
                    "Duration must be greater than zero."
            );
        }

        String unit = matcher.group(2).toLowerCase(Locale.ROOT);
        try {
            return switch (unit) {
                case "s" -> Duration.ofSeconds(amount);
                case "m" -> Duration.ofMinutes(amount);
                case "h" -> Duration.ofHours(amount);
                case "d" -> Duration.ofDays(amount);
                default -> throw new IllegalArgumentException(
                        "Unsupported duration unit in '" + raw + "'."
                );
            };
        } catch (ArithmeticException exception) {
            throw new IllegalArgumentException(
                    "Duration '" + raw + "' overflows the supported range.",
                    exception
            );
        }
    }
}
