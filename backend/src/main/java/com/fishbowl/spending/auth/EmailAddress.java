package com.fishbowl.spending.auth;

import jakarta.validation.Constraint;
import jakarta.validation.Payload;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/** The rules for an email address someone types. */
@Target(ElementType.FIELD)
@Retention(RetentionPolicy.RUNTIME)
@Constraint(validatedBy = {})
@NotBlank(message = "Enter your email address")
@Email(message = "Enter a valid email address")
@Size(max = 254, message = "Enter a valid email address")
@interface EmailAddress {

    String message() default "Enter a valid email address";

    Class<?>[] groups() default {};

    Class<? extends Payload>[] payload() default {};
}
