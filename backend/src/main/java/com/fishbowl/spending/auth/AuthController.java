package com.fishbowl.spending.auth;

import com.fishbowl.spending.common.FieldException;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.nio.charset.StandardCharsets;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/** Registration and "who am I". Login and logout are handled by {@link SecurityConfig}. */
@RestController
@RequestMapping("/api/auth")
public class AuthController {

    /** BCrypt only reads the first 72 bytes of a password. */
    private static final int MAX_PASSWORD_BYTES = 72;

    private final UserRepository users;
    private final PasswordEncoder passwordEncoder;

    public AuthController(UserRepository users, PasswordEncoder passwordEncoder) {
        this.users = users;
        this.passwordEncoder = passwordEncoder;
    }

    public record RegisterRequest(
            @NotBlank(message = "Enter your email address")
            @Email(message = "Enter a valid email address")
            @Size(max = 254, message = "Enter a valid email address")
            String email,
            @NotBlank(message = "Choose a password")
            @Size(min = 8, message = "Use at least 8 characters")
            String password) {
    }

    public record UserResponse(Long id, String email) {
    }

    @PostMapping("/register")
    @ResponseStatus(HttpStatus.CREATED)
    public UserResponse register(@Valid @RequestBody RegisterRequest request) {
        if (request.password().getBytes(StandardCharsets.UTF_8).length > MAX_PASSWORD_BYTES) {
            throw new FieldException(HttpStatus.BAD_REQUEST, "password", "Use a shorter password (72 characters at most)");
        }
        String email = SecurityConfig.normalizeEmail(request.email());
        if (users.existsByEmail(email)) {
            throw emailTaken();
        }
        try {
            User user = users.saveAndFlush(new User(email, passwordEncoder.encode(request.password())));
            return new UserResponse(user.getId(), user.getEmail());
        } catch (DataIntegrityViolationException e) {
            // Two registrations for the same address raced past the check above.
            throw emailTaken();
        }
    }

    @GetMapping("/me")
    public UserResponse me(@AuthenticationPrincipal CurrentUser user) {
        return new UserResponse(user.id(), user.email());
    }

    private static FieldException emailTaken() {
        return new FieldException(HttpStatus.CONFLICT, "email", "An account with this email already exists");
    }
}
