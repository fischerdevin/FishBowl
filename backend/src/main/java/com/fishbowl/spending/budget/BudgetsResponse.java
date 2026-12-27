package com.fishbowl.spending.budget;

import com.fishbowl.spending.category.CategoryResponse;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.List;

public record BudgetsResponse(
        YearMonth month, Progress overall, List<WeekProgress> weeks, List<CategoryProgress> categories) {

    /**
     * @param amount the budget, or null if there is none
     * @param remaining below zero when over budget, or null if there is no budget
     */
    public record Progress(BigDecimal amount, BigDecimal spent, BigDecimal remaining) {

        static Progress of(BigDecimal amount, BigDecimal spent) {
            return new Progress(amount, spent, amount == null ? null : amount.subtract(spent));
        }
    }

    /** Unspent money doesn't roll over into the next week. */
    public record WeekProgress(int week, LocalDate firstDay, LocalDate lastDay, Progress progress) {
    }

    public record CategoryProgress(CategoryResponse category, Progress progress) {
    }
}
