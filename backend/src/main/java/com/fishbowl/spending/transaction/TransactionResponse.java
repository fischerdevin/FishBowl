package com.fishbowl.spending.transaction;

import com.fishbowl.spending.category.CategoryResponse;
import java.math.BigDecimal;
import java.time.LocalDate;

public record TransactionResponse(
        Long id,
        String merchant,
        BigDecimal amount,
        LocalDate date,
        CategoryResponse category,
        PaymentMethod paymentMethod,
        TransactionSource source,
        String notes) {

    public static TransactionResponse from(Transaction transaction) {
        return new TransactionResponse(
                transaction.getId(),
                transaction.getMerchant(),
                transaction.getAmount(),
                transaction.getDate(),
                CategoryResponse.from(transaction.getCategory()),
                transaction.getPaymentMethod(),
                transaction.getSource(),
                transaction.getNotes());
    }
}
