package com.fishbowl.spending.budget;

import com.fishbowl.spending.budget.BudgetRepository.Target;
import com.fishbowl.spending.budget.BudgetsRequest.CategoryAmount;
import com.fishbowl.spending.budget.BudgetsRequest.WeekAmount;
import com.fishbowl.spending.budget.BudgetsResponse.CategoryProgress;
import com.fishbowl.spending.budget.BudgetsResponse.Progress;
import com.fishbowl.spending.budget.BudgetsResponse.WeekProgress;
import com.fishbowl.spending.category.Category;
import com.fishbowl.spending.category.CategoryRepository;
import com.fishbowl.spending.category.CategoryResponse;
import com.fishbowl.spending.common.FieldException;
import com.fishbowl.spending.transaction.TransactionRepository;
import com.fishbowl.spending.transaction.TransactionRepository.CategoryTotal;
import com.fishbowl.spending.transaction.TransactionRepository.DayTotal;
import java.math.BigDecimal;
import java.time.YearMonth;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional
public class BudgetService {

    private final BudgetRepository budgets;
    private final CategoryRepository categories;
    private final TransactionRepository transactions;

    BudgetService(BudgetRepository budgets, CategoryRepository categories, TransactionRepository transactions) {
        this.budgets = budgets;
        this.categories = categories;
        this.transactions = transactions;
    }

    @Transactional(readOnly = true)
    public BudgetsResponse get(Long userId, YearMonth month) {
        Map<Target, BigDecimal> amounts = budgets.findInEffect(userId, month);
        Map<Long, BigDecimal> spent = transactions
                .totalsByCategory(userId, month.atDay(1), month.atEndOfMonth()).stream()
                .collect(Collectors.toMap(CategoryTotal::categoryId, CategoryTotal::total));
        List<DayTotal> days = transactions.totalsByDay(userId, month.atDay(1), month.atEndOfMonth());
        BigDecimal totalSpent = spent.values().stream().reduce(BigDecimal.ZERO, BigDecimal::add);
        return new BudgetsResponse(
                month,
                Progress.of(amounts.get(Target.OVERALL), totalSpent),
                BudgetWeek.of(month).stream()
                        .map(week -> new WeekProgress(week.number(), week.firstDay(), week.lastDay(),
                                Progress.of(amounts.get(Target.week(week.number())), spentIn(week, days))))
                        .toList(),
                categories.findAllByOrderBySortOrder().stream()
                        .map(category -> new CategoryProgress(
                                CategoryResponse.from(category),
                                Progress.of(amounts.get(Target.category(category.getId())),
                                        spent.getOrDefault(category.getId(), BigDecimal.ZERO))))
                        .toList());
    }

    /** Applies from this month on. Earlier months, and later months with a change of their own, stay as they are. */
    public BudgetsResponse update(Long userId, YearMonth month, BudgetsRequest request) {
        Set<Long> known = categories.findAll().stream().map(Category::getId).collect(Collectors.toSet());
        if (!request.categories().stream().map(CategoryAmount::categoryId).allMatch(known::contains)) {
            throw new FieldException(HttpStatus.BAD_REQUEST, "categories", "Unknown category");
        }
        Map<Target, BigDecimal> current = budgets.findInEffect(userId, month);
        if (!Boolean.TRUE.equals(request.preserveOverall())) {
            setIfChanged(userId, Target.OVERALL, month, request.overall(), current);
        }
        for (WeekAmount week : request.weeks()) {
            setIfChanged(userId, Target.week(week.week()), month, week.amount(), current);
        }
        for (CategoryAmount category : request.categories()) {
            setIfChanged(userId, Target.category(category.categoryId()), month, category.amount(), current);
        }
        return get(userId, month);
    }

    private void setIfChanged(
            Long userId, Target target, YearMonth month, BigDecimal amount, Map<Target, BigDecimal> current) {
        BigDecimal existing = current.get(target);
        boolean same = amount == null ? existing == null : existing != null && amount.compareTo(existing) == 0;
        if (!same) {
            budgets.set(userId, target, month, amount);
        }
    }

    private static BigDecimal spentIn(BudgetWeek week, List<DayTotal> days) {
        return days.stream()
                .filter(day -> week.contains(day.date()))
                .map(DayTotal::total)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
    }
}
