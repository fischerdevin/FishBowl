package com.fishbowl.spending.receipt;

import com.fishbowl.spending.category.Category;
import com.fishbowl.spending.transaction.PaymentMethod;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

/** An uploaded receipt. Holds the whole file, so {@link ReceiptRepository} reads only the columns it needs. */
@Entity
@Table(name = "receipts")
public class Receipt {

    /** What was read from a receipt, after checking. Null where the user has to fill it in. */
    record Details(
            String merchant,
            BigDecimal amount,
            LocalDate date,
            Category category,
            PaymentMethod paymentMethod,
            List<ReceiptField> unsure) {

        static final Details NONE = new Details(null, null, null, null, null, List.of());
    }

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private Long userId;

    @Column(nullable = false)
    private String fileName;

    @Column(nullable = false)
    private String contentType;

    @Column(nullable = false)
    private byte[] content;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private ReceiptStatus status;

    private String merchant;

    @Column(precision = 12, scale = 2)
    private BigDecimal amount;

    @Column(name = "receipt_date")
    private LocalDate date;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "category_id")
    private Category category;

    @Enumerated(EnumType.STRING)
    private PaymentMethod paymentMethod;

    @Column(nullable = false)
    private String[] unsureFields;

    @Column(nullable = false)
    private Instant createdAt = Instant.now();

    protected Receipt() {
    }

    Receipt(Long userId, String fileName, ReceiptFileType type, byte[] content, Details details) {
        this.userId = userId;
        this.fileName = fileName;
        this.contentType = type.contentType();
        this.content = content;
        this.status = details == Details.NONE ? ReceiptStatus.UNREADABLE : ReceiptStatus.READ;
        this.merchant = details.merchant();
        this.amount = details.amount();
        this.date = details.date();
        this.category = details.category();
        this.paymentMethod = details.paymentMethod();
        this.unsureFields = details.unsure().stream().map(Enum::name).toArray(String[]::new);
    }

    public Long getId() {
        return id;
    }
}
