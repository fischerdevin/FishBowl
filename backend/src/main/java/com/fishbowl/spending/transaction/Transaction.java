package com.fishbowl.spending.transaction;

import com.fishbowl.spending.card.Card;
import com.fishbowl.spending.card.CardType;
import com.fishbowl.spending.category.Category;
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
import java.time.LocalDate;

@Entity
@Table(name = "transactions")
public class Transaction {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, updatable = false)
    private Long userId;

    @Column(nullable = false)
    private String merchant;

    @Column(nullable = false, precision = 12, scale = 2)
    private BigDecimal amount;

    @Column(name = "transaction_date", nullable = false)
    private LocalDate date;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "category_id")
    private Category category;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private PaymentMethod paymentMethod;

    /** The named card that paid, if the user chose one. */
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "card_id")
    private Card card;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, updatable = false)
    private TransactionSource source;

    private String notes;

    protected Transaction() {
    }

    public Transaction(Long userId, TransactionSource source) {
        this.userId = userId;
        this.source = source;
    }

    /** @param paymentMethod used only without a card, because a card's type decides the method */
    public void update(String merchant, BigDecimal amount, LocalDate date, Category category,
            Card card, PaymentMethod paymentMethod, String notes) {
        this.merchant = merchant;
        this.amount = amount;
        this.date = date;
        this.category = category;
        this.card = card;
        this.paymentMethod = card == null ? paymentMethod
                : card.getType() == CardType.CREDIT ? PaymentMethod.CREDIT_CARD : PaymentMethod.DEBIT_CARD;
        this.notes = notes;
    }

    public Long getId() {
        return id;
    }

    public String getMerchant() {
        return merchant;
    }

    public BigDecimal getAmount() {
        return amount;
    }

    public LocalDate getDate() {
        return date;
    }

    public Category getCategory() {
        return category;
    }

    public PaymentMethod getPaymentMethod() {
        return paymentMethod;
    }

    public Card getCard() {
        return card;
    }

    public TransactionSource getSource() {
        return source;
    }

    public String getNotes() {
        return notes;
    }
}
