package com.fishbowl.spending.receipt;

import com.fishbowl.spending.transaction.PaymentMethod;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Set;

/** Reads the details of a purchase from a picture or PDF of its receipt. */
public interface ReceiptReader {

    /**
     * @param categories the category names to choose from
     * @throws ReceiptReaderException if the receipt couldn't be read
     */
    Reading read(byte[] content, ReceiptFileType type, List<String> categories);

    /**
     * What a reader found. The values are unchecked, and null where the receipt doesn't say.
     *
     * @param unsure the fields the user should look at closely
     */
    record Reading(
            String merchant,
            BigDecimal amount,
            LocalDate date,
            String category,
            PaymentMethod paymentMethod,
            Set<ReceiptField> unsure) {
    }

    /** The message must not contain anything from the receipt, because it is logged. */
    class ReceiptReaderException extends RuntimeException {

        public ReceiptReaderException(String message) {
            super(message);
        }
    }
}
