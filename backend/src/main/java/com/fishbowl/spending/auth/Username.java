package com.fishbowl.spending.auth;

import jakarta.validation.Constraint;
import jakarta.validation.Payload;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/** The rules for a username. It has no @, so that a login can always tell it from an email address. */
@Target(ElementType.FIELD)
@Retention(RetentionPolicy.RUNTIME)
@Constraint(validatedBy = {})
@NotBlank(message = "Choose a username")
@Size(min = 3, max = 30, message = "Use 3 to 30 characters")
@Pattern(regexp = "[A-Za-z0-9._-]*", message = "Use only letters, numbers, dots, dashes and underscores")
@interface Username {

    String message() default "Choose another username";

    Class<?>[] groups() default {};

    Class<? extends Payload>[] payload() default {};
}
