package com.fishbowl.spending.dashboard;

import com.fishbowl.spending.auth.CurrentUser;
import com.fishbowl.spending.dashboard.DashboardResponse.MonthTotal;
import com.fishbowl.spending.transaction.TransactionRepository;
import com.fishbowl.spending.transaction.TransactionRepository.CategoryComparison;
import com.fishbowl.spending.transaction.TransactionRepository.DayTotal;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Set;
import java.util.stream.IntStream;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

@RestController
public class InsightsController {
    private static final Set<Integer> PERIODS = Set.of(3, 6, 12);

    private final TransactionRepository transactions;

    public InsightsController(TransactionRepository transactions) {
        this.transactions = transactions;
    }

    /**
     * @param months how many months before the selected one were asked for
     * @param recordedMonths how many of those the averages cover: the ones since the user's first expense
     * @param monthlyTotals the covered months and then the selected one, each up to the same day of the month
     */
    public record Insights(LocalDate through, LocalDate previousThrough, int months, int recordedMonths,
            BigDecimal currentTotal, BigDecimal previousTotal, BigDecimal monthlyAverage,
            List<MonthTotal> monthlyTotals, List<CategoryChange> categories) {}

    public record CategoryChange(Long categoryId, String categoryName, BigDecimal currentTotal,
            BigDecimal previousTotal, BigDecimal monthlyAverage) {}

    /**
     * Compares a month with the month before it and with the average of the months before it. A month in progress is
     * compared with the same days of earlier months, a finished one with all of them.
     */
    @GetMapping("/api/insights")
    public Insights get(@AuthenticationPrincipal CurrentUser user, @RequestParam YearMonth month,
            @RequestParam LocalDate today, @RequestParam(defaultValue = "12") int months) {
        if (!PERIODS.contains(months)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Months must be 3, 6 or 12");
        }
        YearMonth previous = month.minusMonths(1);
        boolean inProgress = month.equals(YearMonth.from(today));
        LocalDate through = inProgress ? today : month.atEndOfMonth();
        LocalDate previousThrough = inProgress ? today.minusMonths(1) : previous.atEndOfMonth();
        int lastDay = inProgress ? today.getDayOfMonth() : 31;

        LocalDate firstExpense = transactions.firstDate(user.id());
        int recorded = firstExpense == null ? 0
                : (int) Math.clamp(ChronoUnit.MONTHS.between(YearMonth.from(firstExpense), month), 0, months);
        LocalDate start = month.minusMonths(months).atDay(1);

        List<DayTotal> days = transactions.totalsByDay(user.id(), start, through).stream()
                .filter(day -> day.date().getDayOfMonth() <= lastDay)
                .toList();
        List<MonthTotal> monthlyTotals = IntStream.rangeClosed(-recorded, 0)
                .mapToObj(month::plusMonths)
                .map(m -> new MonthTotal(m, total(days, m)))
                .toList();
        BigDecimal currentTotal = total(days, month);
        BigDecimal earlierTotal = days.stream().map(DayTotal::total).reduce(BigDecimal.ZERO, BigDecimal::add)
                .subtract(currentTotal);

        List<CategoryChange> categories = transactions.compareCategories(
                        user.id(), month.atDay(1), through, previous.atDay(1), start, lastDay)
                .stream()
                .map((CategoryComparison c) -> new CategoryChange(c.categoryId(), c.categoryName(), c.currentTotal(),
                        c.previousTotal(), average(c.earlierTotal(), recorded)))
                .toList();
        return new Insights(through, previousThrough, months, recorded, currentTotal, total(days, previous),
                average(earlierTotal, recorded), monthlyTotals, categories);
    }

    private static BigDecimal total(List<DayTotal> days, YearMonth month) {
        return days.stream()
                .filter(day -> YearMonth.from(day.date()).equals(month))
                .map(DayTotal::total)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    private static BigDecimal average(BigDecimal total, int months) {
        return total.divide(BigDecimal.valueOf(Math.max(months, 1)), 2, RoundingMode.HALF_UP);
    }
}
