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
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
@Transactional
public class TransactionService {

    private static final int PAGE_SIZE = 25;
    private static final LocalDate EARLIEST_DATE = LocalDate.of(1970, 1, 1);

    private final TransactionRepository transactions;
    private final CategoryRepository categories;
    private final CardRepository cards;

    public TransactionService(
            TransactionRepository transactions, CategoryRepository categories, CardRepository cards) {
        this.transactions = transactions;
        this.categories = categories;
        this.cards = cards;
    }

    @Transactional(readOnly = true)
    public Page<TransactionResponse> search(
            Long userId, YearMonth month, List<Long> categoryIds, PaymentMethod paymentMethod, Long cardId,
            String query, int page) {
        Specification<Transaction> filter = (t, q, cb) -> cb.equal(t.get("userId"), userId);
        if (month != null) {
            filter = filter.and((t, q, cb) -> cb.between(t.get("date"), month.atDay(1), month.atEndOfMonth()));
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
        Sort newestFirst = Sort.by(Sort.Direction.DESC, "date", "id");
        return transactions.findAll(filter, PageRequest.of(Math.max(page, 0), PAGE_SIZE, newestFirst))
                .map(TransactionResponse::from);
    }

    public TransactionResponse create(Long userId, TransactionRequest request) {
        Transaction transaction = new Transaction(userId, TransactionSource.MANUAL);
        apply(userId, request, transaction);
        return TransactionResponse.from(transactions.save(transaction));
    }

    public TransactionResponse update(Long userId, Long id, TransactionRequest request) {
        Transaction transaction = find(userId, id);
        apply(userId, request, transaction);
        return TransactionResponse.from(transaction);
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
