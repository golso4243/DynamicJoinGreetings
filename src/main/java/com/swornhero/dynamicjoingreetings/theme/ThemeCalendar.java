package com.swornhero.dynamicjoingreetings.theme;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.MonthDay;
import java.time.YearMonth;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.time.format.ResolverStyle;
import java.util.Locale;

public final class ThemeCalendar {
    private static final DateTimeFormatter ISO_DATE_FORMAT =
            DateTimeFormatter.ISO_LOCAL_DATE
                    .withResolverStyle(ResolverStyle.STRICT);

    private ThemeCalendar() {
    }

    public static boolean matches(ThemeSchedule schedule, LocalDate date) {
        if (schedule == null || date == null) {
            return false;
        }

        return switch (schedule.type) {
            case FIXED_DATE -> matchesFixedDate(schedule, date);
            case ANNUAL_RANGE -> matchesAnnualRange(schedule, date);
            case WESTERN_EASTER -> date.equals(westernEaster(date.getYear()));
            case NTH_WEEKDAY -> matchesNthWeekday(schedule, date);
            case DATE_RANGE -> matchesDateRange(schedule, date);
        };
    }

    public static LocalDate westernEaster(int year) {
        int a = year % 19;
        int b = year / 100;
        int c = year % 100;
        int d = b / 4;
        int e = b % 4;
        int f = (b + 8) / 25;
        int g = (b - f + 1) / 3;
        int h = (19 * a + b - d - g + 15) % 30;
        int i = c / 4;
        int k = c % 4;
        int l = (32 + 2 * e + 2 * i - h - k) % 7;
        int m = (a + 11 * h + 22 * l) / 451;
        int month = (h + l - 7 * m + 114) / 31;
        int day = ((h + l - 7 * m + 114) % 31) + 1;
        return LocalDate.of(year, month, day);
    }

    public static MonthDay parseMonthDay(String value, String field) {
        if (value == null || !value.matches("\\d{2}-\\d{2}")) {
            throw new IllegalArgumentException(
                    field + " must use MM-DD."
            );
        }

        try {
            int month = Integer.parseInt(value.substring(0, 2));
            int day = Integer.parseInt(value.substring(3, 5));
            validateMonthDay(month, day, field);
            return MonthDay.of(month, day);
        } catch (RuntimeException exception) {
            throw new IllegalArgumentException(
                    field + " is not a valid month/day: " + value,
                    exception
            );
        }
    }

    public static LocalDate parseIsoDate(String value, String field) {
        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException(
                    field + " must be an ISO date yyyy-MM-dd."
            );
        }

        try {
            return LocalDate.parse(value, ISO_DATE_FORMAT);
        } catch (DateTimeParseException exception) {
            throw new IllegalArgumentException(
                    field + " must be a strict ISO date yyyy-MM-dd: " + value,
                    exception
            );
        }
    }

    public static DayOfWeek parseWeekday(String value, String field) {
        if (value == null || !value.equals(value.toUpperCase(Locale.ROOT))) {
            throw new IllegalArgumentException(
                    field + " must be an uppercase DayOfWeek name."
            );
        }

        try {
            return DayOfWeek.valueOf(value);
        } catch (IllegalArgumentException exception) {
            throw new IllegalArgumentException(
                    field + " must be an uppercase DayOfWeek name.",
                    exception
            );
        }
    }

    public static void validateMonthDay(int month, int day, String field) {
        if (month < 1 || month > 12) {
            throw new IllegalArgumentException(
                    field + " month must be between 1 and 12."
            );
        }

        int maxDay = YearMonth.of(2024, month).lengthOfMonth();
        if (day < 1 || day > maxDay) {
            throw new IllegalArgumentException(
                    field + " day " + day + " is invalid for month " + month + "."
            );
        }
    }

    public static LocalDate nthWeekdayOfMonth(
            int year,
            int month,
            DayOfWeek weekday,
            int ordinal
    ) {
        LocalDate firstOfMonth = LocalDate.of(year, month, 1);
        int delta = weekday.getValue() - firstOfMonth.getDayOfWeek().getValue();
        if (delta < 0) {
            delta += 7;
        }

        LocalDate firstOccurrence = firstOfMonth.plusDays(delta);
        LocalDate candidate = firstOccurrence.plusWeeks(ordinal - 1L);
        if (candidate.getMonthValue() != month) {
            return null;
        }

        return candidate;
    }

    private static boolean matchesFixedDate(
            ThemeSchedule schedule,
            LocalDate date
    ) {
        if (date.getMonthValue() != schedule.month) {
            return false;
        }

        if (schedule.day == 29 && schedule.month == 2 && !date.isLeapYear()) {
            return false;
        }

        return date.getDayOfMonth() == schedule.day;
    }

    private static boolean matchesAnnualRange(
            ThemeSchedule schedule,
            LocalDate date
    ) {
        MonthDay current = MonthDay.from(date);
        MonthDay start = schedule.startMonthDay;
        MonthDay end = schedule.endMonthDay;

        if (!start.isAfter(end)) {
            return !current.isBefore(start) && !current.isAfter(end);
        }

        return !current.isBefore(start) || !current.isAfter(end);
    }

    private static boolean matchesNthWeekday(
            ThemeSchedule schedule,
            LocalDate date
    ) {
        LocalDate occurrence = nthWeekdayOfMonth(
                date.getYear(),
                schedule.month,
                schedule.weekday,
                schedule.ordinal
        );
        return date.equals(occurrence);
    }

    private static boolean matchesDateRange(
            ThemeSchedule schedule,
            LocalDate date
    ) {
        return !date.isBefore(schedule.startDate)
                && !date.isAfter(schedule.endDate);
    }
}
