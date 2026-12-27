package com.fishbowl.spending.receipt;

import com.fishbowl.spending.category.Category;
import com.fishbowl.spending.category.CategoryRepository;
import com.fishbowl.spending.common.FieldException;
import com.fishbowl.spending.receipt.Receipt.Details;
import com.fishbowl.spending.receipt.ReceiptReader.Reading;
import com.fishbowl.spending.receipt.ReceiptReader.ReceiptReaderException;
import com.fishbowl.spending.transaction.TransactionRequest;
import com.fishbowl.spending.transaction.TransactionResponse;
import com.fishbowl.spending.transaction.TransactionService;
import jakarta.validation.Validator;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
public class ReceiptService {

    private static final Logger log = LoggerFactory.getLogger(ReceiptService.class);
    private static final int MAX_FILE_NAME = 255;

    private final ReceiptRepository receipts;
    private final ReceiptReader reader;
    private final CategoryRepository categories;
    private final TransactionService transactions;
    private final Validator validator;

    ReceiptService(ReceiptRepository receipts, ReceiptReader reader, CategoryRepository categories,
            TransactionService transactions, Validator validator) {
        this.receipts = receipts;
        this.reader = reader;
        this.categories = categories;
        this.transactions = transactions;
        this.validator = validator;
    }

    /** Not transactional: reading can take a minute, too long to hold a database connection. */
    public ReceiptResponse upload(Long userId, String fileName, byte[] content) {
        ReceiptFileType type = ReceiptFileType.detect(content)
                .orElseThrow(() -> new FieldException(
                        HttpStatus.UNSUPPORTED_MEDIA_TYPE, "file", "Choose a JPEG, PNG, WebP or PDF file"));
        Receipt receipt = receipts.save(new Receipt(userId, cleanName(fileName), type, content, read(content, type)));
        return get(userId, receipt.getId());
    }

    @Transactional(readOnly = true)
    public List<ReceiptResponse> list(Long userId) {
        return receipts.findSummaries(userId).stream().map(ReceiptResponse::from).toList();
    }

    @Transactional(readOnly = true)
    public ReceiptResponse get(Long userId, Long id) {
        return receipts.findSummary(userId, id).map(ReceiptResponse::from).orElseThrow(ReceiptService::notFound);
    }

    @Transactional(readOnly = true)
    public ReceiptRepository.File getFile(Long userId, Long id) {
        return receipts.findFile(userId, id).orElseThrow(ReceiptService::notFound);
    }

    @Transactional
    public TransactionResponse confirm(Long userId, Long id, TransactionRequest request) {
        if (receipts.markSaved(userId, id) == 0) {
            throw notFound();
        }
        return transactions.createFromReceipt(userId, id, request);
    }

    /** Keeps the transaction the receipt was saved as. */
    @Transactional
    public void delete(Long userId, Long id) {
        if (receipts.delete(userId, id) == 0) {
            throw notFound();
        }
    }

    private Details read(byte[] content, ReceiptFileType type) {
        List<Category> available = categories.findAllByOrderBySortOrder();
        try {
            return check(reader.read(content, type, available.stream().map(Category::getName).toList()), available);
        } catch (ReceiptReaderException e) {
            log.warn("Couldn't read a receipt: {}", e.getMessage());
            return Details.NONE;
        }
    }

    /** Drops whatever couldn't be saved as a transaction, so the user is asked for it instead. */
    private Details check(Reading reading, List<Category> available) {
        String merchant = valid("merchant", reading.merchant() == null ? null : reading.merchant().strip());
        BigDecimal amount = valid("amount", reading.amount() == null ? null : reading.amount().stripTrailingZeros());
        LocalDate date = reading.date() != null && TransactionService.dateProblem(reading.date()) == null
                ? reading.date()
                : null;
        if (merchant == null && amount == null && date == null) {
            return Details.NONE;
        }
        Category category = available.stream()
                .filter(c -> c.getName().equalsIgnoreCase(reading.category()))
                .findFirst()
                .orElse(null);

        Set<ReceiptField> unsure = new HashSet<>(reading.unsure());
        if (merchant == null) unsure.remove(ReceiptField.MERCHANT);
        if (amount == null) unsure.remove(ReceiptField.AMOUNT);
        if (date == null) unsure.remove(ReceiptField.DATE);
        if (category == null) unsure.remove(ReceiptField.CATEGORY);
        if (reading.paymentMethod() == null) unsure.remove(ReceiptField.PAYMENT_METHOD);
        return new Details(merchant, amount == null ? null : amount.setScale(2, RoundingMode.UNNECESSARY), date,
                category, reading.paymentMethod(), unsure.stream().sorted().toList());
    }

    /** Returns the value if a transaction would accept it for this field, or else null. */
    private <T> T valid(String field, T value) {
        return validator.validateValue(TransactionRequest.class, field, value).isEmpty() ? value : null;
    }

    private static String cleanName(String fileName) {
        String name = fileName == null ? "" : fileName.substring(fileName.lastIndexOf('/') + 1).strip();
        if (name.isEmpty()) {
            return "Receipt";
        }
        return name.length() > MAX_FILE_NAME ? name.substring(0, MAX_FILE_NAME) : name;
    }

    /** Someone else's receipt is reported as missing, so ids reveal nothing. */
    private static ResponseStatusException notFound() {
        return new ResponseStatusException(HttpStatus.NOT_FOUND, "Receipt not found");
    }
}
