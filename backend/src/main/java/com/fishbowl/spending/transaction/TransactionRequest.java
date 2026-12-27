package com.fishbowl.spending.transaction;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;
import java.time.LocalDate;

public record TransactionRequest(
        @NotBlank(message = "Enter a merchant")
        @Size(max = 120, message = "Keep the merchant under 120 characters")
        String merchant,
        @NotNull(message = "Enter an amount")
        @DecimalMin(value = "0.01", message = "Enter an amount above zero")
        @Digits(integer = 10, fraction = 2, message = "Enter an amount in dollars and cents")
        BigDecimal amount,
        @NotNull(message = "Choose a date")
        LocalDate date,
        @NotNull(message = "Choose a category")
        Long categoryId,
        /** Required without a card. With one, the card's type decides. */
        PaymentMethod paymentMethod,
        Long cardId,
        @Size(max = 500, message = "Keep notes under 500 characters")
        String notes) {
}
