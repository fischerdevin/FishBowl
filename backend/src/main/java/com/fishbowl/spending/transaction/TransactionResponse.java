package com.fishbowl.spending.transaction;

import com.fishbowl.spending.card.Card;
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
        PaidCard card,
        TransactionSource source,
        String notes) {

    public record PaidCard(Long id, String name) {

        private static PaidCard from(Card card) {
            return card == null ? null : new PaidCard(card.getId(), card.getName());
        }
    }

    public static TransactionResponse from(Transaction transaction) {
        return new TransactionResponse(
                transaction.getId(),
                transaction.getMerchant(),
                transaction.getAmount(),
                transaction.getDate(),
                CategoryResponse.from(transaction.getCategory()),
                transaction.getPaymentMethod(),
                PaidCard.from(transaction.getCard()),
                transaction.getSource(),
                transaction.getNotes());
    }
}
