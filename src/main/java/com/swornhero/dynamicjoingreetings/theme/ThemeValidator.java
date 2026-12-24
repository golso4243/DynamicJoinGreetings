package com.swornhero.dynamicjoingreetings.theme;

import com.google.gson.Gson;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.swornhero.dynamicjoingreetings.config.DynamicJoinGreetingsConfig;
import com.swornhero.dynamicjoingreetings.message.MessageRenderer;

import java.nio.file.Path;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.MonthDay;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.regex.Pattern;

public final class ThemeValidator {
    private static final Pattern THEME_ID =
            Pattern.compile("^[a-z0-9_-]+$");
    private static final Gson GSON = new Gson();

    private ThemeValidator() {
    }

    public static ThemeDefinition validate(
            String json,
            String sourceLabel,
            Path sourcePath
    ) {
        JsonElement parsed;
        try {
            parsed = JsonParser.parseString(json);
        } catch (RuntimeException exception) {
            throw new IllegalArgumentException(
                    sourceLabel + ": JSON is malformed: " + exception.getMessage(),
                    exception
            );
        }

        if (parsed == null || !parsed.isJsonObject()) {
            throw new IllegalArgumentException(
                    sourceLabel + ": theme file must be a JSON object."
            );
        }

        JsonObject object = parsed.getAsJsonObject();
        requireField(object, "id", sourceLabel);
        requireField(object, "displayName", sourceLabel);
        requireField(object, "enabled", sourceLabel);
        requireField(object, "category", sourceLabel);
        requireField(object, "priority", sourceLabel);
        requireField(object, "schedule", sourceLabel);

        ThemeFile file;
        try {
            file = GSON.fromJson(object, ThemeFile.class);
        } catch (RuntimeException exception) {
            throw new IllegalArgumentException(
                    sourceLabel + ": could not parse theme fields: "
                            + exception.getMessage(),
                    exception
            );
        }

        if (file.id == null || file.id.isBlank()) {
            throw new IllegalArgumentException(
                    sourceLabel + " (id): id is required."
            );
        }

        if (!file.id.equals(file.id.toLowerCase(Locale.ROOT))
                || !THEME_ID.matcher(file.id).matches()) {
            throw new IllegalArgumentException(
                    sourceLabel + " (id): id must match [a-z0-9_-]+."
            );
        }

        if (file.displayName == null || file.displayName.isBlank()) {
            throw new IllegalArgumentException(
                    sourceLabel + " (displayName): displayName is required."
            );
        }

        if (file.enabled == null) {
            throw new IllegalArgumentException(
                    sourceLabel + " (enabled): enabled is required."
            );
        }

        if (file.category == null) {
            throw new IllegalArgumentException(
                    sourceLabel + " (category): category must be SEASON, HOLIDAY, or CUSTOM."
            );
        }

        if (file.priority == null) {
            throw new IllegalArgumentException(
                    sourceLabel + " (priority): priority must be an integer."
            );
        }

        ThemeSchedule schedule = parseSchedule(file.schedule, sourceLabel);
        Double chance = file.themedMessageChance;
        if (chance != null
                && (!Double.isFinite(chance) || chance < 0.0 || chance > 1.0)) {
            throw new IllegalArgumentException(
                    sourceLabel
                            + " (themedMessageChance): chance must be a finite value between 0 and 1."
            );
        }

        ThemePool firstJoin = parsePool(
                file.firstJoin,
                sourceLabel + ".firstJoin"
        );
        ThemePool returningJoin = parsePool(
                file.returningJoin,
                sourceLabel + ".returningJoin"
        );

        return new ThemeDefinition(
                file.id,
                file.displayName,
                file.enabled,
                file.category,
                file.priority,
                schedule,
                file.messageMode,
                chance,
                firstJoin,
                returningJoin,
                sourcePath,
                sourceLabel
        );
    }

    public static ThemeSchedule parseSchedule(
            ThemeFile.ScheduleFile schedule,
            String sourceLabel
    ) {
        if (schedule == null || schedule.type == null || schedule.type.isBlank()) {
            throw new IllegalArgumentException(
                    sourceLabel + " (schedule.type): schedule type is required."
            );
        }

        ScheduleType type;
        try {
            type = ScheduleType.valueOf(schedule.type);
        } catch (IllegalArgumentException exception) {
            throw new IllegalArgumentException(
                    sourceLabel + " (schedule.type): unknown schedule type "
                            + schedule.type + ".",
                    exception
            );
        }

        return switch (type) {
            case FIXED_DATE -> {
                if (schedule.month == null || schedule.day == null) {
                    throw new IllegalArgumentException(
                            sourceLabel
                                    + " (schedule): FIXED_DATE requires numeric month and day."
                    );
                }
                ThemeCalendar.validateMonthDay(
                        schedule.month,
                        schedule.day,
                        sourceLabel + ".schedule"
                );
                yield ThemeSchedule.fixedDate(schedule.month, schedule.day);
            }
            case ANNUAL_RANGE -> {
                MonthDay start = ThemeCalendar.parseMonthDay(
                        schedule.start,
                        sourceLabel + ".schedule.start"
                );
                MonthDay end = ThemeCalendar.parseMonthDay(
                        schedule.end,
                        sourceLabel + ".schedule.end"
                );
                yield ThemeSchedule.annualRange(start, end);
            }
            case WESTERN_EASTER -> ThemeSchedule.westernEaster();
            case NTH_WEEKDAY -> {
                if (schedule.month == null
                        || schedule.month < 1
                        || schedule.month > 12) {
                    throw new IllegalArgumentException(
                            sourceLabel
                                    + " (schedule.month): NTH_WEEKDAY month must be 1-12."
                    );
                }
                DayOfWeek weekday = ThemeCalendar.parseWeekday(
                        schedule.weekday,
                        sourceLabel + ".schedule.weekday"
                );
                if (schedule.ordinal == null
                        || schedule.ordinal < 1
                        || schedule.ordinal > 5) {
                    throw new IllegalArgumentException(
                            sourceLabel
                                    + " (schedule.ordinal): ordinal must be 1-5."
                    );
                }
                yield ThemeSchedule.nthWeekday(
                        schedule.month,
                        weekday,
                        schedule.ordinal
                );
            }
            case DATE_RANGE -> {
                LocalDate start = ThemeCalendar.parseIsoDate(
                        schedule.start,
                        sourceLabel + ".schedule.start"
                );
                LocalDate end = ThemeCalendar.parseIsoDate(
                        schedule.end,
                        sourceLabel + ".schedule.end"
                );
                if (end.isBefore(start)) {
                    throw new IllegalArgumentException(
                            sourceLabel
                                    + " (schedule): DATE_RANGE end cannot be before start."
                    );
                }
                yield ThemeSchedule.dateRange(start, end);
            }
        };
    }

    private static ThemePool parsePool(
            ThemeFile.ThemePoolFile pool,
            String field
    ) {
        if (pool == null) {
            return null;
        }

        boolean enabled = pool.enabled == null || pool.enabled;
        List<DynamicJoinGreetingsConfig.MessageEntry> messages =
                pool.messages == null ? List.of() : pool.messages;
        validateMessages(field, messages);
        return new ThemePool(enabled, copyMessages(messages));
    }

    public static void validateMessages(
            String poolName,
            List<DynamicJoinGreetingsConfig.MessageEntry> messages
    ) {
        Set<String> messageIds = new HashSet<>();

        for (int index = 0; index < messages.size(); index++) {
            DynamicJoinGreetingsConfig.MessageEntry message = messages.get(index);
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
                        poolName + " contains duplicate message ID: " + message.id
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

            for (int lineIndex = 0; lineIndex < message.lines.size(); lineIndex++) {
                String line = message.lines.get(lineIndex);
                if (line == null || line.isBlank()) {
                    throw new IllegalArgumentException(
                            poolName + "." + message.id
                                    + ".lines[" + lineIndex + "] cannot be blank."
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

    public static List<DynamicJoinGreetingsConfig.MessageEntry> copyMessages(
            List<DynamicJoinGreetingsConfig.MessageEntry> messages
    ) {
        List<DynamicJoinGreetingsConfig.MessageEntry> copy = new ArrayList<>();
        for (DynamicJoinGreetingsConfig.MessageEntry message : messages) {
            copy.add(new DynamicJoinGreetingsConfig.MessageEntry(
                    message.id,
                    message.weight,
                    message.lines
            ));
        }
        return List.copyOf(copy);
    }

    private static void requireField(
            JsonObject object,
            String field,
            String sourceLabel
    ) {
        if (!object.has(field) || object.get(field).isJsonNull()) {
            throw new IllegalArgumentException(
                    sourceLabel + " (" + field + "): required field is missing."
            );
        }
    }
}
