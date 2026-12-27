package com.fishbowl.spending.receipt;

import com.fishbowl.spending.category.CategoryResponse;
import com.fishbowl.spending.transaction.PaymentMethod;
import com.fishbowl.spending.transaction.TransactionResponse;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.stream.Stream;

/** @param transaction what the receipt was saved as, or null while it waits for review */
public record ReceiptResponse(
        Long id,
        String fileName,
        String contentType,
        ReceiptStatus status,
        String merchant,
        BigDecimal amount,
        LocalDate date,
        CategoryResponse category,
        PaymentMethod paymentMethod,
        List<ReceiptField> unsureFields,
        Instant createdAt,
        TransactionResponse transaction) {

    static ReceiptResponse from(ReceiptRepository.Summary receipt) {
        // If the saved expense was deleted since, the receipt is waiting for review again.
        ReceiptStatus status = receipt.status() == ReceiptStatus.SAVED && receipt.transaction() == null
                ? ReceiptStatus.READ
                : receipt.status();
        return new ReceiptResponse(
                receipt.id(),
                receipt.fileName(),
                receipt.contentType(),
                status,
                receipt.merchant(),
                receipt.amount(),
                receipt.date(),
                receipt.category() == null ? null : CategoryResponse.from(receipt.category()),
                receipt.paymentMethod(),
                Stream.of(receipt.unsureFields()).map(ReceiptField::valueOf).toList(),
                receipt.createdAt(),
                receipt.transaction() == null ? null : TransactionResponse.from(receipt.transaction()));
    }
}
