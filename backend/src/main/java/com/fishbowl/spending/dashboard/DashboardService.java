package com.fishbowl.spending.dashboard;

import com.fishbowl.spending.budget.BudgetService;
import com.fishbowl.spending.budget.BudgetsResponse;
import com.fishbowl.spending.category.CategoryResponse;
import com.fishbowl.spending.dashboard.DashboardResponse.CategorySpending;
import com.fishbowl.spending.dashboard.DashboardResponse.MonthTotal;
import com.fishbowl.spending.transaction.TransactionRepository;
import com.fishbowl.spending.transaction.TransactionRepository.CategoryTotal;
import com.fishbowl.spending.transaction.TransactionRepository.DayTotal;
import com.fishbowl.spending.transaction.TransactionResponse;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.List;
import java.util.stream.IntStream;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional(readOnly = true)
public class DashboardService {

    private static final int TREND_MONTHS = 6;

    private final TransactionRepository transactions;
    private final BudgetService budgets;

    public DashboardService(TransactionRepository transactions, BudgetService budgets) {
        this.transactions = transactions;
        this.budgets = budgets;
    }

    public DashboardResponse summarize(Long userId, YearMonth month, LocalDate today) {
        YearMonth previousMonth = month.minusMonths(1);
        YearMonth firstMonth = month.minusMonths(TREND_MONTHS - 1);
        List<DayTotal> days = transactions.totalsByDay(userId, firstMonth.atDay(1), month.atEndOfMonth());
        List<CategoryTotal> byCategory =
                transactions.totalsByCategory(userId, month.atDay(1), month.atEndOfMonth());

        // A month in progress is compared with the same stretch of the month before, a finished one with all of it.
        boolean inProgress = YearMonth.from(today).equals(month);
        LocalDate comparableEnd = inProgress ? today.minusMonths(1) : previousMonth.atEndOfMonth();

        List<MonthTotal> monthlyTotals = IntStream.range(0, TREND_MONTHS)
                .mapToObj(firstMonth::plusMonths)
                .map(m -> new MonthTotal(m, total(days, m.atDay(1), m.atEndOfMonth())))
                .toList();

        BudgetsResponse budget = budgets.get(userId, month);

        return new DashboardResponse(
                month,
                total(days, month.atDay(1), month.atEndOfMonth()),
                byCategory.stream().mapToLong(CategoryTotal::count).sum(),
                total(days, previousMonth.atDay(1), previousMonth.atEndOfMonth()),
                total(days, previousMonth.atDay(1), comparableEnd),
                budget.overall().amount(),
                budget.overall().remaining(),
                budget.weeks(),
                byCategory.stream()
                        .map(c -> new CategorySpending(
                                new CategoryResponse(c.categoryId(), c.categoryName()), c.total(), c.count()))
                        .toList(),
                monthlyTotals,
                transactions.findTop4ByUserIdAndDateBetweenOrderByDateDescIdDesc(
                                userId, month.atDay(1), month.atEndOfMonth())
                        .stream()
                        .map(TransactionResponse::from)
                        .toList());
    }

    private static BigDecimal total(List<DayTotal> days, LocalDate from, LocalDate to) {
        return days.stream()
                .filter(day -> !day.date().isBefore(from) && !day.date().isAfter(to))
                .map(DayTotal::total)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
    }
}
