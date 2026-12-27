package com.fishbowl.spending.auth;

import com.fishbowl.spending.common.FieldException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.session.SessionInformation;
import org.springframework.security.core.session.SessionRegistry;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

/** Registration, "who am I", and changes to the password and profile picture. Login and logout are handled by {@link SecurityConfig}. */
@RestController
@RequestMapping("/api/auth")
public class AuthController {

    private final UserRepository users;
    private final PasswordEncoder passwordEncoder;
    private final PasswordService passwords;
    private final SessionRegistry sessions;

    AuthController(UserRepository users, PasswordEncoder passwordEncoder, PasswordService passwords,
            SessionRegistry sessions) {
        this.users = users;
        this.passwordEncoder = passwordEncoder;
        this.passwords = passwords;
        this.sessions = sessions;
    }

    public record RegisterRequest(
            @NotBlank(message = "Enter your email address")
            @Email(message = "Enter a valid email address")
            @Size(max = 254, message = "Enter a valid email address")
            String email,
            @NewPassword
            String password,
            @AvatarKey
            String avatar) {
    }

    public record AvatarRequest(@AvatarKey String avatar) {
    }

    public record ChangePasswordRequest(
            @NotBlank(message = "Enter your current password")
            String currentPassword,
            @NewPassword
            String newPassword) {
    }

    public record UserResponse(Long id, String email, boolean passwordLocked, String avatar) {

        private static UserResponse from(User user) {
            return new UserResponse(user.getId(), user.getEmail(), user.isPasswordLocked(), user.getAvatar());
        }
    }

    @PostMapping("/register")
    @ResponseStatus(HttpStatus.CREATED)
    public UserResponse register(@Valid @RequestBody RegisterRequest request) {
        String email = SecurityConfig.normalizeEmail(request.email());
        if (users.existsByEmail(email)) {
            throw emailTaken();
        }
        try {
            return UserResponse.from(users.saveAndFlush(
                    new User(email, passwordEncoder.encode(request.password()), request.avatar())));
        } catch (DataIntegrityViolationException e) {
            // Two registrations for the same address raced past the check above.
            throw emailTaken();
        }
    }

    @GetMapping("/me")
    public UserResponse me(@AuthenticationPrincipal CurrentUser user) {
        // Read again, because the copy in the session is as old as the login.
        return users.findById(user.id()).map(UserResponse::from)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED));
    }

    @PutMapping("/avatar")
    public UserResponse changeAvatar(
            @AuthenticationPrincipal CurrentUser user, @Valid @RequestBody AvatarRequest request) {
        users.setAvatar(user.id(), request.avatar());
        return me(user);
    }

    /** Keeps this session, under a new id, and signs the user out everywhere else. */
    @PutMapping("/password")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void changePassword(
            @AuthenticationPrincipal CurrentUser user,
            @Valid @RequestBody ChangePasswordRequest change,
            HttpServletRequest request) {
        passwords.change(user.id(), change.currentPassword(), change.newPassword());
        String thisSession = request.getSession().getId();
        sessions.getAllSessions(user, false).stream()
                .filter(session -> !session.getSessionId().equals(thisSession))
                .forEach(SessionInformation::expireNow);
        request.changeSessionId();
    }

    private static FieldException emailTaken() {
        return new FieldException(HttpStatus.CONFLICT, "email", "An account with this email already exists");
    }
}
