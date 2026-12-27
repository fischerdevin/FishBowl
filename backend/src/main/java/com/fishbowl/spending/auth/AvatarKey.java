package com.fishbowl.spending.auth;

import jakarta.validation.Constraint;
import jakarta.validation.Payload;
import jakarta.validation.ReportAsSingleViolation;
import jakarta.validation.constraints.Pattern;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/** One of the profile pictures in the web app's public/avatars folder, or null for initials. */
@Target(ElementType.FIELD)
@Retention(RetentionPolicy.RUNTIME)
@Constraint(validatedBy = {})
@ReportAsSingleViolation
@Pattern(regexp = "aquarium-snail|betta|clownfish|coral-branch|diving-helmet"
        + "|mossy-rock|pirate-ship|scallop-shell|seaweed|treasure-chest")
@interface AvatarKey {

    String message() default "Choose one of the pictures";

    Class<?>[] groups() default {};

    Class<? extends Payload>[] payload() default {};
}
