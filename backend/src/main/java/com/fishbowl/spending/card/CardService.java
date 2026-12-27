package com.fishbowl.spending.card;

import com.fishbowl.spending.common.FieldException;
import java.util.List;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
@Transactional
public class CardService {

    private final CardRepository cards;

    CardService(CardRepository cards) {
        this.cards = cards;
    }

    @Transactional(readOnly = true)
    public List<CardResponse> list(Long userId) {
        return cards.list(userId);
    }

    /** Adding the name of a removed card brings that card back. */
    public CardResponse add(Long userId, CardRequest request) {
        Card card = cards.findByName(userId, request.name()).orElseGet(() -> new Card(userId));
        if (card.getId() == null) {
            return save(card, request, false);
        }
        if (!card.isRemoved()) {
            throw nameTaken();
        }
        boolean used = cards.isUsed(card.getId());
        if (used && card.getType() != request.type()) {
            throw new FieldException(HttpStatus.CONFLICT, "type",
                    "Past expenses use a %s card with this name. Choose that type, or use another name"
                            .formatted(card.getType() == CardType.CREDIT ? "credit" : "debit"));
        }
        return save(card, request, used);
    }

    public CardResponse update(Long userId, Long id, CardRequest request) {
        Card card = findActive(userId, id);
        Card sameName = cards.findByName(userId, request.name()).orElse(card);
        if (sameName != card) {
            throw sameName.isRemoved()
                    ? new FieldException(HttpStatus.CONFLICT, "name",
                            "You removed a card with this name. Add it again to bring it back, or use another name")
                    : nameTaken();
        }
        boolean used = cards.isUsed(id);
        if (used && card.getType() != request.type()) {
            throw new FieldException(HttpStatus.CONFLICT, "type",
                    "The type can't change, because expenses already use this card");
        }
        return save(card, request, used);
    }

    public void remove(Long userId, Long id) {
        findActive(userId, id).remove();
    }

    /** Someone else's card is reported as missing, so ids reveal nothing. */
    private Card findActive(Long userId, Long id) {
        return cards.findByIdAndUserId(id, userId)
                .filter(card -> !card.isRemoved())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Card not found"));
    }

    private CardResponse save(Card card, CardRequest request, boolean used) {
        card.update(request.name(), request.type());
        try {
            cards.saveAndFlush(card);
        } catch (DataIntegrityViolationException e) {
            // Another request took the name after the check above.
            throw nameTaken();
        }
        return new CardResponse(card.getId(), card.getName(), card.getType(), false, used);
    }

    private static FieldException nameTaken() {
        return new FieldException(HttpStatus.CONFLICT, "name", "You already have a card with this name");
    }
}
