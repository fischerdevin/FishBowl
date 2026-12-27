package com.fishbowl.spending.budget;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.time.YearMonth;
import java.util.List;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class BudgetWeekTest {

    @ParameterizedTest
    @CsvSource({"2026-02,28", "2028-02,29", "2026-04,30", "2026-01,31"})
    void coversEveryDayOfTheMonthOnce(YearMonth month, int lastDay) {
        List<BudgetWeek> weeks = BudgetWeek.of(month);

        assertEquals(List.of(1, 8, 15, 22), weeks.stream().map(week -> week.firstDay().getDayOfMonth()).toList());
        assertEquals(List.of(7, 14, 21, lastDay), weeks.stream().map(week -> week.lastDay().getDayOfMonth()).toList());
        month.atDay(1).datesUntil(month.plusMonths(1).atDay(1)).forEach(
                date -> assertEquals(1, weeks.stream().filter(week -> week.contains(date)).count()));
    }
}
