package com.swornhero.dynamicjoingreetings.theme;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.MonthDay;

public final class ThemeSchedule {
    public final ScheduleType type;
    public final Integer month;
    public final Integer day;
    public final MonthDay startMonthDay;
    public final MonthDay endMonthDay;
    public final DayOfWeek weekday;
    public final Integer ordinal;
    public final LocalDate startDate;
    public final LocalDate endDate;

    private ThemeSchedule(
            ScheduleType type,
            Integer month,
            Integer day,
            MonthDay startMonthDay,
            MonthDay endMonthDay,
            DayOfWeek weekday,
            Integer ordinal,
            LocalDate startDate,
            LocalDate endDate
    ) {
        this.type = type;
        this.month = month;
        this.day = day;
        this.startMonthDay = startMonthDay;
        this.endMonthDay = endMonthDay;
        this.weekday = weekday;
        this.ordinal = ordinal;
        this.startDate = startDate;
        this.endDate = endDate;
    }

    public static ThemeSchedule fixedDate(int month, int day) {
        return new ThemeSchedule(
                ScheduleType.FIXED_DATE,
                month,
                day,
                null,
                null,
                null,
                null,
                null,
                null
        );
    }

    public static ThemeSchedule annualRange(MonthDay start, MonthDay end) {
        return new ThemeSchedule(
                ScheduleType.ANNUAL_RANGE,
                null,
                null,
                start,
                end,
                null,
                null,
                null,
                null
        );
    }

    public static ThemeSchedule westernEaster() {
        return new ThemeSchedule(
                ScheduleType.WESTERN_EASTER,
                null,
                null,
                null,
                null,
                null,
                null,
                null,
                null
        );
    }

    public static ThemeSchedule nthWeekday(
            int month,
            DayOfWeek weekday,
            int ordinal
    ) {
        return new ThemeSchedule(
                ScheduleType.NTH_WEEKDAY,
                month,
                null,
                null,
                null,
                weekday,
                ordinal,
                null,
                null
        );
    }

    public static ThemeSchedule dateRange(LocalDate start, LocalDate end) {
        return new ThemeSchedule(
                ScheduleType.DATE_RANGE,
                null,
                null,
                null,
                null,
                null,
                null,
                start,
                end
        );
    }
}
