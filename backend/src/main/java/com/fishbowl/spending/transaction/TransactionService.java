package com.fishbowl.spending.transaction;

import com.fishbowl.spending.card.Card;
import com.fishbowl.spending.card.CardRepository;
import com.fishbowl.spending.category.Category;
import com.fishbowl.spending.category.CategoryRepository;
import com.fishbowl.spending.common.FieldException;
import java.time.Clock;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.List;
import java.util.Locale;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
@Transactional
public class TransactionService {

    private static final Sort NEWEST_FIRST = Sort.by(Sort.Direction.DESC, "date", "id");
    private static final int PAGE_SIZE = 25;
    private static final LocalDate EARLIEST_DATE = LocalDate.of(1970, 1, 1);

    private final TransactionRepository transactions;
    private final CategoryRepository categories;
    private final CardRepository cards;

    private final RecurringTemplates templates;

    public TransactionService(
            TransactionRepository transactions, CategoryRepository categories, CardRepository cards, RecurringTemplates templates) {
        this.transactions = transactions;
        this.categories = categories;
        this.cards = cards;
        this.templates = templates;
    }

    @Transactional(readOnly = true)
    public Page<TransactionResponse> search(
            Long userId, YearMonth month, LocalDate through, List<Long> categoryIds, PaymentMethod paymentMethod, Long cardId,
            String query, int page) {
        return transactions.findAll(
                        filters(userId, month, through, categoryIds, paymentMethod, cardId, query),
                        PageRequest.of(Math.max(page, 0), PAGE_SIZE, NEWEST_FIRST))
                .map(TransactionResponse::from);
    }

    @Transactional(readOnly = true)
    public String exportCsv(Long userId, YearMonth month, LocalDate through, List<Long> categoryIds, PaymentMethod paymentMethod,
            Long cardId, String query) {
        var matches = transactions.findAll(filters(userId, month, through, categoryIds, paymentMethod, cardId, query),
                Pageable.unpaged(NEWEST_FIRST));
        StringBuilder csv = new StringBuilder("Date,Merchant,Amount,Category,Payment method,Card,Notes\r\n");
        for (Transaction row : matches) {
            csv.append(String.join(",", row.getDate().toString(), csvText(row.getMerchant()),
                    row.getAmount().toPlainString(), csvText(row.getCategory().getName()),
                    row.getPaymentMethod().name(), csvText(row.getCard() == null ? null : row.getCard().getName()),
                    csvText(row.getNotes()))).append("\r\n");
        }
        return csv.toString();
    }

    private static String csvText(String value) {
        if (value == null) return "";
        String trimmed = value.stripLeading();
        if ((!trimmed.isEmpty() && "=+-@".indexOf(trimmed.charAt(0)) >= 0)
                || value.startsWith("\t") || value.startsWith("\r") || value.startsWith("\n")) {
            value = "'" + value;
        }
        return "\"" + value.replace("\"", "\"\"") + "\"";
    }

    private Specification<Transaction> filters(Long userId, YearMonth month, LocalDate through, List<Long> categoryIds,
            PaymentMethod paymentMethod, Long cardId, String query) {
        Specification<Transaction> filter = (t, q, cb) -> cb.equal(t.get("userId"), userId);
        if (month != null) {
            filter = filter.and((t, q, cb) -> cb.between(t.get("date"), month.atDay(1), month.atEndOfMonth()));
        }
        if (through != null) {
            filter = filter.and((t, q, cb) -> cb.lessThanOrEqualTo(t.<LocalDate>get("date"), through));
        }
        if (categoryIds != null && !categoryIds.isEmpty()) {
            filter = filter.and((t, q, cb) -> t.get("category").get("id").in(categoryIds));
        }
        if (paymentMethod != null) {
            filter = filter.and((t, q, cb) -> cb.equal(t.get("paymentMethod"), paymentMethod));
        }
        if (cardId != null) {
            filter = filter.and((t, q, cb) -> cb.equal(t.get("card").get("id"), cardId));
        }
        if (query != null && !query.isBlank()) {
            String pattern = "%" + escapeLike(query.strip().toLowerCase(Locale.ROOT)) + "%";
            filter = filter.and((t, q, cb) -> cb.like(cb.lower(t.get("merchant")), pattern, '\\'));
        }
        return filter;
    }

    public TransactionResponse create(Long userId, TransactionRequest request, Frequency frequency) {
        Transaction transaction = new Transaction(userId, TransactionSource.MANUAL);
        apply(userId, request, transaction);
        return saveWithTemplate(userId, transactions.save(transaction), frequency);
    }

    public TransactionResponse update(Long userId, Long id, TransactionRequest request, Frequency frequency) {
        Transaction transaction = find(userId, id);
        apply(userId, request, transaction);
        return saveWithTemplate(userId, transaction, frequency);
    }

    private TransactionResponse saveWithTemplate(Long userId, Transaction transaction, Frequency frequency) {
        TransactionResponse purchase = TransactionResponse.from(transaction);
        if (frequency != null) templates.save(userId, purchase, frequency);
        return purchase;
    }

    public void delete(Long userId, Long id) {
        transactions.delete(find(userId, id));
    }

    /** Someone else's transaction is reported as missing, so ids reveal nothing. */
    private Transaction find(Long userId, Long id) {
        return transactions.findByIdAndUserId(id, userId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Transaction not found"));
    }

    private void apply(Long userId, TransactionRequest request, Transaction transaction) {
        // The latest calendar date anywhere is at most one day ahead of UTC.
        LocalDate latestDate = LocalDate.now(Clock.systemUTC()).plusDays(1);
        if (request.date().isAfter(latestDate)) {
            throw new FieldException(HttpStatus.BAD_REQUEST, "date", "The date can't be in the future");
        }
        if (request.date().isBefore(EARLIEST_DATE)) {
            throw new FieldException(HttpStatus.BAD_REQUEST, "date", "Check the year");
        }
        Category category = categories.findById(request.categoryId())
                .orElseThrow(() -> new FieldException(HttpStatus.BAD_REQUEST, "categoryId", "Choose a category"));
        Card card = request.cardId() == null ? null : findCard(userId, request.cardId(), transaction.getCard());
        if (card == null && request.paymentMethod() == null) {
            throw new FieldException(HttpStatus.BAD_REQUEST, "paymentMethod", "Choose a payment method");
        }
        String notes = request.notes() == null || request.notes().isBlank() ? null : request.notes().strip();
        transaction.update(request.merchant().strip(), request.amount(), request.date(), category,
                card, request.paymentMethod(), notes);
    }

    /** A removed card can stay on the expense that has it, but can't be chosen again. */
    private Card findCard(Long userId, Long cardId, Card current) {
        return cards.findByIdAndUserId(cardId, userId)
                .filter(card -> !card.isRemoved() || card == current)
                .orElseThrow(() -> new FieldException(HttpStatus.BAD_REQUEST, "cardId", "Choose another card"));
    }

    private static String escapeLike(String text) {
        return text.replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_");
    }
}
