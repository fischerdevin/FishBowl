package com.fishbowl.spending.budget;

import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import java.math.BigDecimal;
import java.util.List;

/** A null amount means no budget. Weeks and categories that are left out keep the budget they have. */
public record BudgetsRequest(
        @DecimalMin(value = "0.01", message = "Enter an amount above zero")
        @Digits(integer = 10, fraction = 2, message = "Enter an amount in dollars and cents")
        BigDecimal overall,
        Boolean preserveOverall,
        @NotNull
        List<@NotNull @Valid WeekAmount> weeks,
        @NotNull
        List<@NotNull @Valid CategoryAmount> categories) {

    public record WeekAmount(
            @NotNull
            @Min(1)
            @Max(4)
            Integer week,
            @DecimalMin(value = "0.01", message = "Enter an amount above zero")
            @Digits(integer = 10, fraction = 2, message = "Enter an amount in dollars and cents")
            BigDecimal amount) {
    }

    public record CategoryAmount(
            @NotNull
            Long categoryId,
            @DecimalMin(value = "0.01", message = "Enter an amount above zero")
            @Digits(integer = 10, fraction = 2, message = "Enter an amount in dollars and cents")
            BigDecimal amount) {
    }
}
