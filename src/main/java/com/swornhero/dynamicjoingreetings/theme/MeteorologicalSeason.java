package com.swornhero.dynamicjoingreetings.theme;

import java.time.LocalDate;
import java.time.MonthDay;

public final class MeteorologicalSeason {
    private MeteorologicalSeason() {
    }

    public static String northernHemisphere(LocalDate date) {
        MonthDay monthDay = MonthDay.from(date);

        if (!monthDay.isBefore(MonthDay.of(3, 1))
                && !monthDay.isAfter(MonthDay.of(5, 31))) {
            return "Spring";
        }

        if (!monthDay.isBefore(MonthDay.of(6, 1))
                && !monthDay.isAfter(MonthDay.of(8, 31))) {
            return "Summer";
        }

        if (!monthDay.isBefore(MonthDay.of(9, 1))
                && !monthDay.isAfter(MonthDay.of(11, 30))) {
            return "Autumn";
        }

        return "Winter";
    }
}
