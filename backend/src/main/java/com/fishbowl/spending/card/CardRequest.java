package com.fishbowl.spending.card;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record CardRequest(
        @NotBlank(message = "Enter a name for the card")
        @Size(max = 40, message = "Keep the name to 40 characters")
        @Pattern(regexp = "(?U)(\\D*\\d){0,4}\\D*", message = "Use a name with 4 digits at most, not the card number")
        String name,
        @NotNull(message = "Choose credit or debit")
        CardType type) {

    public CardRequest {
        name = name == null ? null : name.strip();
    }
}
