package com.fishbowl.spending.budget;

import com.fishbowl.spending.auth.CurrentUser;
import jakarta.validation.Valid;
import java.time.YearMonth;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/budgets")
public class BudgetController {

    private final BudgetService budgets;

    public BudgetController(BudgetService budgets) {
        this.budgets = budgets;
    }

    @GetMapping
    public BudgetsResponse get(@AuthenticationPrincipal CurrentUser user, @RequestParam YearMonth month) {
        return budgets.get(user.id(), month);
    }

    @PutMapping
    public BudgetsResponse update(
            @AuthenticationPrincipal CurrentUser user,
            @RequestParam YearMonth month,
            @Valid @RequestBody BudgetsRequest request) {
        return budgets.update(user.id(), month, request);
    }
}
