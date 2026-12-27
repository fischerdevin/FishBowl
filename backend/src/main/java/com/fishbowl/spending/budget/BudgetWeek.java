package com.fishbowl.spending.budget;

import java.time.LocalDate;
import java.time.YearMonth;
import java.util.List;

/**
 * One of the four budget weeks of a month: days 1-7, 8-14, 15-21, and 22 to the end. Every week stays
 * inside its month, and paydays on the 1st and 15th start a week.
 *
 * @param number 1 to 4
 */
record BudgetWeek(int number, LocalDate firstDay, LocalDate lastDay) {

    static List<BudgetWeek> of(YearMonth month) {
        return List.of(
                new BudgetWeek(1, month.atDay(1), month.atDay(7)),
                new BudgetWeek(2, month.atDay(8), month.atDay(14)),
                new BudgetWeek(3, month.atDay(15), month.atDay(21)),
                new BudgetWeek(4, month.atDay(22), month.atEndOfMonth()));
    }

    boolean contains(LocalDate date) {
        return !date.isBefore(firstDay) && !date.isAfter(lastDay);
    }
}
