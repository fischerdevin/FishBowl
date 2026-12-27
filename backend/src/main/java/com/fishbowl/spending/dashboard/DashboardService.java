package com.fishbowl.spending.dashboard;

import com.fishbowl.spending.category.CategoryResponse;
import com.fishbowl.spending.dashboard.DashboardResponse.CategorySpending;
import com.fishbowl.spending.dashboard.DashboardResponse.TrendPoint;
import com.fishbowl.spending.transaction.TransactionRepository;
import com.fishbowl.spending.transaction.TransactionRepository.CategoryTotal;
import com.fishbowl.spending.transaction.TransactionRepository.DayTotal;
import com.fishbowl.spending.transaction.TransactionResponse;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional(readOnly = true)
public class DashboardService {

    private final TransactionRepository transactions;

    public DashboardService(TransactionRepository transactions) {
        this.transactions = transactions;
    }

    public DashboardResponse summarize(Long userId, YearMonth month, LocalDate today) {
        YearMonth previousMonth = month.minusMonths(1);
        BigDecimal[] current = runningTotals(userId, month);
        BigDecimal[] previous = runningTotals(userId, previousMonth);
        List<CategoryTotal> byCategory =
                transactions.totalsByCategory(userId, month.atDay(1), month.atEndOfMonth());

        boolean inProgress = YearMonth.from(today).equals(month);
        int lastDay = inProgress ? today.getDayOfMonth() : month.lengthOfMonth();
        BigDecimal previousTotal = previous[previous.length - 1];
        // A finished month is compared with all of the month before it, even if that one was longer.
        BigDecimal previousTotalToDate =
                inProgress ? previous[Math.min(lastDay, previous.length) - 1] : previousTotal;

        List<TrendPoint> trend = new ArrayList<>();
        for (int day = 1; day <= Math.max(current.length, previous.length); day++) {
            trend.add(new TrendPoint(
                    day,
                    day <= lastDay ? current[day - 1] : null,
                    day <= previous.length ? previous[day - 1] : null));
        }

        return new DashboardResponse(
                month,
                current[current.length - 1],
                byCategory.stream().mapToLong(CategoryTotal::count).sum(),
                previousTotal,
                previousTotalToDate,
                byCategory.stream()
                        .map(c -> new CategorySpending(
                                new CategoryResponse(c.categoryId(), c.categoryName()), c.total(), c.count()))
                        .toList(),
                trend,
                transactions.findTop5ByUserIdAndDateBetweenOrderByDateDescIdDesc(
                                userId, month.atDay(1), month.atEndOfMonth())
                        .stream()
                        .map(TransactionResponse::from)
                        .toList());
    }

    /** Element {@code i} is the amount spent from the 1st through day {@code i + 1}. */
    private BigDecimal[] runningTotals(Long userId, YearMonth month) {
        BigDecimal[] totals = new BigDecimal[month.lengthOfMonth()];
        Arrays.fill(totals, BigDecimal.ZERO.setScale(2));
        for (DayTotal day : transactions.totalsByDay(userId, month.atDay(1), month.atEndOfMonth())) {
            totals[day.date().getDayOfMonth() - 1] = day.total();
        }
        for (int i = 1; i < totals.length; i++) {
            totals[i] = totals[i].add(totals[i - 1]);
        }
        return totals;
    }
}
