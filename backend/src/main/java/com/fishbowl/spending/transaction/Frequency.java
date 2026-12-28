package com.fishbowl.spending.transaction;

import java.time.LocalDate;
import java.time.YearMonth;

public enum Frequency {
    WEEKLY, MONTHLY;

    LocalDate next(LocalDate scheduled, int anchorDay) {
        if (this == WEEKLY) return scheduled.plusWeeks(1);
        YearMonth month = YearMonth.from(scheduled).plusMonths(1);
        return month.atDay(Math.min(anchorDay, month.lengthOfMonth()));
    }
}
