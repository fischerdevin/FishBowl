package com.fishbowl.spending.card;

import com.fishbowl.spending.auth.CurrentUser;
import jakarta.validation.Valid;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/cards")
public class CardController {

    private final CardService cards;

    public CardController(CardService cards) {
        this.cards = cards;
    }

    @GetMapping
    public List<CardResponse> list(@AuthenticationPrincipal CurrentUser user) {
        return cards.list(user.id());
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public CardResponse add(@AuthenticationPrincipal CurrentUser user, @Valid @RequestBody CardRequest request) {
        return cards.add(user.id(), request);
    }

    @PutMapping("/{id}")
    public CardResponse update(
            @AuthenticationPrincipal CurrentUser user, @PathVariable Long id, @Valid @RequestBody CardRequest request) {
        return cards.update(user.id(), id, request);
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void remove(@AuthenticationPrincipal CurrentUser user, @PathVariable Long id) {
        cards.remove(user.id(), id);
    }
}
