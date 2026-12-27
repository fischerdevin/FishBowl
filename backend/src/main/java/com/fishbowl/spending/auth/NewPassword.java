package com.fishbowl.spending.auth;

import jakarta.validation.Constraint;
import jakarta.validation.ConstraintValidator;
import jakarta.validation.ConstraintValidatorContext;
import jakarta.validation.Payload;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;
import java.nio.charset.StandardCharsets;

/** The rules for a password someone chooses, at sign-up or when changing it. */
@Target(ElementType.FIELD)
@Retention(RetentionPolicy.RUNTIME)
@Constraint(validatedBy = NewPassword.Validator.class)
@interface NewPassword {

    String message() default "Choose another password";

    Class<?>[] groups() default {};

    Class<? extends Payload>[] payload() default {};

    class Validator implements ConstraintValidator<NewPassword, String> {

        private static final int MIN_LENGTH = 8;
        /** BCrypt only reads the first 72 bytes of a password. */
        private static final int MAX_BYTES = 72;

        @Override
        public boolean isValid(String password, ConstraintValidatorContext context) {
            String problem = problem(password);
            if (problem == null) {
                return true;
            }
            context.disableDefaultConstraintViolation();
            context.buildConstraintViolationWithTemplate(problem).addConstraintViolation();
            return false;
        }

        private static String problem(String password) {
            if (password == null || password.isBlank()) {
                return "Choose a password";
            }
            if (password.length() < MIN_LENGTH) {
                return "Use at least 8 characters";
            }
            return password.getBytes(StandardCharsets.UTF_8).length > MAX_BYTES
                    ? "Use a shorter password (72 characters at most)"
                    : null;
        }
    }
}
