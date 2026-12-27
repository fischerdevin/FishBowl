package com.fishbowl.spending.card;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

/** A card known only by the name its owner gave it. */
@Entity
@Table(name = "cards")
public class Card {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, updatable = false)
    private Long userId;

    @Column(nullable = false)
    private String name;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private CardType type;

    @Column(nullable = false)
    private boolean removed;

    protected Card() {
    }

    Card(Long userId) {
        this.userId = userId;
    }

    /** Also brings back a removed card. */
    void update(String name, CardType type) {
        this.name = name;
        this.type = type;
        this.removed = false;
    }

    /** Hides the card from new expenses. Those already paid with it keep it. */
    void remove() {
        removed = true;
    }

    public Long getId() {
        return id;
    }

    public String getName() {
        return name;
    }

    public CardType getType() {
        return type;
    }

    public boolean isRemoved() {
        return removed;
    }
}
