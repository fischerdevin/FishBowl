package com.fishbowl.spending.dashboard;

import com.fishbowl.spending.budget.BudgetsResponse.WeekProgress;
import com.fishbowl.spending.category.CategoryResponse;
import com.fishbowl.spending.transaction.TransactionResponse;
import java.math.BigDecimal;
import java.time.YearMonth;
import java.util.List;

/**
 * @param previousTotalToDate last month's spending up to the same day, so a month in progress is
 *     compared with an equal stretch of time
 * @param budget the overall budget, or null if there is none
 * @param budgetRemaining below zero when over budget, or null if there is no budget
 */
public record DashboardResponse(
        YearMonth month,
        BigDecimal total,
        long transactionCount,
        BigDecimal previousTotal,
        BigDecimal previousTotalToDate,
        BigDecimal budget,
        BigDecimal budgetRemaining,
        List<WeekProgress> weeks,
        List<CategorySpending> categories,
        List<MonthTotal> monthlyTotals,
        List<TransactionResponse> recent) {

    public record CategorySpending(CategoryResponse category, BigDecimal total, long transactionCount) {
    }

    /** Six months, oldest first, ending with the requested month. */
    public record MonthTotal(YearMonth month, BigDecimal total) {
    }
}
