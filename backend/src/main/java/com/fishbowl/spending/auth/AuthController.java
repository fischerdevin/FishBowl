package com.fishbowl.spending.auth;

import com.fishbowl.spending.common.FieldException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.oauth2.client.registration.ClientRegistrationRepository;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/** Registration, "who am I", and changes to the password, username and profile picture. Login and logout are handled by {@link SecurityConfig}. */
@RestController
@RequestMapping("/api/auth")
public class AuthController {

    private final UserRepository users;
    private final PasswordEncoder passwordEncoder;
    private final PasswordService passwords;
    private final AccountSessions sessions;
    private final EmailVerification verification;
    private final AccountEmails emails;
    private final AuthLimits limits;
    private final Accounts accounts;
    private final boolean googleAvailable;

    AuthController(UserRepository users, PasswordEncoder passwordEncoder, PasswordService passwords,
            AccountSessions sessions, EmailVerification verification, AccountEmails emails, AuthLimits limits,
            Accounts accounts, ObjectProvider<ClientRegistrationRepository> google) {
        this.users = users;
        this.passwordEncoder = passwordEncoder;
        this.passwords = passwords;
        this.sessions = sessions;
        this.verification = verification;
        this.emails = emails;
        this.limits = limits;
        this.accounts = accounts;
        this.googleAvailable = google.getIfAvailable() != null;
    }

    public record RegisterRequest(
            @Username String username,
            @EmailAddress String email,
            @NewPassword String password,
            @AvatarKey String avatar) {
    }

    public record UsernameRequest(@Username String username) {
    }

    public record AvatarRequest(@AvatarKey String avatar) {
    }

    public record ChangePasswordRequest(
            @NotBlank(message = "Enter your current password")
            String currentPassword,
            @NewPassword
            String newPassword) {
    }

    public record ConfirmPasswordRequest(@NotBlank(message = "Enter your password") String password) {
    }

    /** What the login page can offer besides a password. */
    public record SignInOptions(boolean google) {
    }

    @GetMapping("/options")
    public SignInOptions options() {
        return new SignInOptions(googleAvailable);
    }

    @PostMapping("/register")
    @ResponseStatus(HttpStatus.CREATED)
    public UserResponse register(@Valid @RequestBody RegisterRequest body, HttpServletRequest request) {
        limits.beforeSignUp(request.getRemoteAddr());
        String email = SecurityConfig.normalizeEmail(body.email());
        if (users.existsByEmail(email)) {
            throw EmailVerification.emailTaken();
        }
        if (users.findByUsername(body.username()).isPresent()) {
            throw usernameTaken();
        }
        User user;
        try {
            user = users.saveAndFlush(new User(
                    email, body.username(), passwordEncoder.encode(body.password()), body.avatar()));
        } catch (DataIntegrityViolationException e) {
            // Two registrations for the same address or username raced past the checks above.
            throw users.existsByEmail(email) ? EmailVerification.emailTaken() : usernameTaken();
        }
        emails.inBackground("verification", () ->
                verification.issue(user.getId()).ifPresent(emails::sendVerification));
        return accounts.get(user.getId());
    }

    @GetMapping("/me")
    public UserResponse me(@AuthenticationPrincipal CurrentUser user) {
        return accounts.get(user.id());
    }

    @PutMapping("/username")
    public UserResponse changeUsername(
            @AuthenticationPrincipal CurrentUser user, @Valid @RequestBody UsernameRequest request) {
        if (users.findByUsername(request.username()).filter(owner -> !owner.getId().equals(user.id())).isPresent()) {
            throw usernameTaken();
        }
        try {
            users.setUsername(user.id(), request.username());
        } catch (DataIntegrityViolationException e) {
            throw usernameTaken();
        }
        return me(user);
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
        limits.beforePassword(user.email(), request.getRemoteAddr());
        passwords.change(user.id(), change.currentPassword(), change.newPassword());
        limits.passwordAccepted(user.email(), request.getRemoteAddr());
        sessions.end(user.id(), request.getSession().getId());
        request.changeSessionId();
    }

    private static FieldException usernameTaken() {
        return new FieldException(HttpStatus.CONFLICT, "username", "Someone already uses this username");
    }

    /** Proves again who is using this session, which some changes in Settings need. */
    @PostMapping("/confirm-password")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void confirmPassword(
            @AuthenticationPrincipal CurrentUser user,
            @Valid @RequestBody ConfirmPasswordRequest body,
            HttpServletRequest request) {
        limits.beforePassword(user.email(), request.getRemoteAddr());
        if (!passwords.matches(user.id(), body.password())) {
            throw new FieldException(HttpStatus.BAD_REQUEST, "password", "That isn't your password");
        }
        limits.passwordAccepted(user.email(), request.getRemoteAddr());
        AccountSessions.confirmed(request.getSession());
    }
}
