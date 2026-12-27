package com.fishbowl.spending.card;

/** @param used whether any expense was paid with the card */
public record CardResponse(Long id, String name, CardType type, boolean removed, boolean used) {
}
