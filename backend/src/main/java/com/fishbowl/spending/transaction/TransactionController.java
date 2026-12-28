package com.fishbowl.spending.transaction;

import com.fishbowl.spending.auth.CurrentUser;
import jakarta.validation.Valid;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.List;
import org.springframework.data.domain.Page;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/transactions")
public class TransactionController {

    private final TransactionService transactions;

    public TransactionController(TransactionService transactions) {
        this.transactions = transactions;
    }

    public record TransactionPage(List<TransactionResponse> items, int page, int totalPages, long totalItems) {
    }

    @GetMapping
    public TransactionPage list(
            @AuthenticationPrincipal CurrentUser user,
            @RequestParam(required = false) YearMonth month,
            @RequestParam(required = false) LocalDate through,
            @RequestParam(required = false) List<Long> categoryId,
            @RequestParam(required = false) PaymentMethod paymentMethod,
            @RequestParam(required = false) Long cardId,
            @RequestParam(required = false) String query,
            @RequestParam(defaultValue = "0") int page) {
        Page<TransactionResponse> result =
                transactions.search(user.id(), month, through, categoryId, paymentMethod, cardId, query, page);
        return new TransactionPage(
                result.getContent(), result.getNumber(), result.getTotalPages(), result.getTotalElements());
    }

    @GetMapping(value = "/export", produces = "text/csv;charset=UTF-8")
    public ResponseEntity<String> export(
            @AuthenticationPrincipal CurrentUser user,
            @RequestParam(required = false) YearMonth month,
            @RequestParam(required = false) LocalDate through,
            @RequestParam(required = false) List<Long> categoryId,
            @RequestParam(required = false) PaymentMethod paymentMethod,
            @RequestParam(required = false) Long cardId,
            @RequestParam(required = false) String query) {
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=fishbowl-transactions.csv")
                .body(transactions.exportCsv(user.id(), month, through, categoryId, paymentMethod, cardId, query));
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public TransactionResponse create(
            @AuthenticationPrincipal CurrentUser user, @RequestParam(required = false) Frequency frequency, @Valid @RequestBody TransactionRequest request) {
        return transactions.create(user.id(), request, frequency);
    }

    @PutMapping("/{id}")
    public TransactionResponse update(
            @AuthenticationPrincipal CurrentUser user,
            @PathVariable Long id,
            @RequestParam(required = false) Frequency frequency, @Valid @RequestBody TransactionRequest request) {
        return transactions.update(user.id(), id, request, frequency);
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@AuthenticationPrincipal CurrentUser user, @PathVariable Long id) {
        transactions.delete(user.id(), id);
    }
}
