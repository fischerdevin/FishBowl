package com.fishbowl.spending.transaction;

import com.fishbowl.spending.auth.CurrentUser;
import jakarta.validation.Valid;
import java.time.LocalDate;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/recurring")
public class RecurringController {
    private final RecurringTemplates templates;
    private final TransactionService transactions;

    public RecurringController(RecurringTemplates templates, TransactionService transactions) {
        this.templates = templates;
        this.transactions = transactions;
    }

    @GetMapping
    public List<RecurringTemplates.Template> list(@AuthenticationPrincipal CurrentUser user) {
        return templates.list(user.id());
    }

    @PostMapping("/{id}/confirm")
    @ResponseStatus(HttpStatus.CREATED)
    @Transactional
    public TransactionResponse confirm(@AuthenticationPrincipal CurrentUser user, @PathVariable long id,
            @RequestParam LocalDate scheduled, @Valid @RequestBody TransactionRequest request) {
        templates.advance(user.id(), id, scheduled);
        return transactions.create(user.id(), request, null);
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void stop(@AuthenticationPrincipal CurrentUser user, @PathVariable long id) {
        templates.stop(user.id(), id);
    }
}
