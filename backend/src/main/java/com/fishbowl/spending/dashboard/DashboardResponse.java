package com.fishbowl.spending.dashboard;

import com.fishbowl.spending.category.CategoryResponse;
import com.fishbowl.spending.transaction.TransactionResponse;
import java.math.BigDecimal;
import java.time.YearMonth;
import java.util.List;

/**
 * @param previousTotalToDate last month's spending up to the same day, so a month in progress is
 *     compared with an equal stretch of time
 */
public record DashboardResponse(
        YearMonth month,
        BigDecimal total,
        long transactionCount,
        BigDecimal previousTotal,
        BigDecimal previousTotalToDate,
        List<CategorySpending> categories,
        List<TrendPoint> trend,
        List<TransactionResponse> recent) {

    public record CategorySpending(CategoryResponse category, BigDecimal total, long transactionCount) {
    }

    /** Running totals by day of month. Null where the month has no such day, or hasn't reached it. */
    public record TrendPoint(int day, BigDecimal current, BigDecimal previous) {
    }
}
