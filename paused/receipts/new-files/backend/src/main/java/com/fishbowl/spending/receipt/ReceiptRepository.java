package com.fishbowl.spending.receipt;

import com.fishbowl.spending.category.Category;
import com.fishbowl.spending.transaction.PaymentMethod;
import com.fishbowl.spending.transaction.Transaction;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.Repository;

interface ReceiptRepository extends Repository<Receipt, Long> {

    /** Everything about a receipt except the file, with the transaction it was saved as, if any. */
    record Summary(
            Long id,
            String fileName,
            String contentType,
            ReceiptStatus status,
            String merchant,
            BigDecimal amount,
            LocalDate date,
            Category category,
            PaymentMethod paymentMethod,
            String[] unsureFields,
            Instant createdAt,
            Transaction transaction) {
    }

    record File(String contentType, byte[] content) {
    }

    String SUMMARY = """
            select new com.fishbowl.spending.receipt.ReceiptRepository$Summary(
                r.id, r.fileName, r.contentType, r.status, r.merchant, r.amount, r.date, c, r.paymentMethod,
                r.unsureFields, r.createdAt, t)
            from Receipt r
            left join r.category c
            left join Transaction t on t.receiptId = r.id
            left join fetch t.category
            where r.userId = :userId
            """;

    Receipt save(Receipt receipt);

    @Query(SUMMARY + " order by r.id desc")
    List<Summary> findSummaries(Long userId);

    @Query(SUMMARY + " and r.id = :id")
    Optional<Summary> findSummary(Long userId, Long id);

    @Query("""
            select new com.fishbowl.spending.receipt.ReceiptRepository$File(r.contentType, r.content)
            from Receipt r where r.userId = :userId and r.id = :id
            """)
    Optional<File> findFile(Long userId, Long id);

    /** Also locks the receipt until the transaction ends, so two confirmations can't overlap. */
    @Modifying
    @Query("update Receipt r set r.status = ReceiptStatus.SAVED where r.userId = :userId and r.id = :id")
    int markSaved(Long userId, Long id);

    @Modifying
    @Query("delete from Receipt r where r.userId = :userId and r.id = :id")
    int delete(Long userId, Long id);
}
