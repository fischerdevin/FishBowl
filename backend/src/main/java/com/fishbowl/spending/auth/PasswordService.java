package com.fishbowl.spending.auth;

import com.fishbowl.spending.auth.EmailLinks.Link;
import com.fishbowl.spending.auth.EmailLinks.Purpose;
import com.fishbowl.spending.common.FieldException;
import java.util.Optional;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
class PasswordService {

    record IssuedReset(String email, String token) {
    }

    record Reset(long userId, String email) {
    }

    private final UserRepository users;
    private final PasswordEncoder passwordEncoder;
    private final EmailLinks links;

    PasswordService(UserRepository users, PasswordEncoder passwordEncoder, EmailLinks links) {
        this.users = users;
        this.passwordEncoder = passwordEncoder;
        this.links = links;
    }

    @Transactional
    public void change(Long userId, String currentPassword, String newPassword) {
        User user = users.lockById(userId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED));
        if (user.isPasswordLocked()) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "This account's password can't be changed");
        }
        // Not a 401, which would tell the app that the session has ended.
        if (!passwordEncoder.matches(currentPassword, user.getPasswordHash())) {
            throw new FieldException(HttpStatus.BAD_REQUEST, "currentPassword", "That isn't your current password");
        }
        if (newPassword.equals(currentPassword)) {
            throw new FieldException(
                    HttpStatus.BAD_REQUEST, "newPassword", "Choose a password that's different from your current one");
        }
        user.setPasswordHash(passwordEncoder.encode(newPassword));
        links.supersedeForNewPassword(user);
    }

    /** Checks the password of someone already signed in. */
    @Transactional(readOnly = true)
    public boolean matches(Long userId, String password) {
        return users.findById(userId).map(user -> passwordEncoder.matches(password, user.getPasswordHash()))
                .orElse(false);
    }

    /** Empty if the address has no account, or one whose password is locked. */
    @Transactional
    public Optional<IssuedReset> issueReset(String email) {
        return users.findIdByEmail(SecurityConfig.normalizeEmail(email))
                .flatMap(users::lockById)
                .filter(user -> !user.isPasswordLocked())
                .map(user -> new IssuedReset(
                        user.getEmail(), links.issue(user.getId(), Purpose.RESET_PASSWORD, user.getEmail())));
    }

    /** Sets the password, or the first one for a Google-only account, and uses up the link with it. */
    @Transactional
    public Reset reset(String token, String newPassword) {
        Link link = links.find(Purpose.RESET_PASSWORD, token);
        User user = users.lockById(link.userId()).orElseThrow(() -> EmailLinks.unusable("invalid"));
        links.use(Purpose.RESET_PASSWORD, token);
        if (user.isPasswordLocked()) {
            throw EmailLinks.unusable("invalid");
        }
        user.setPasswordHash(passwordEncoder.encode(newPassword));
        if (!user.isEmailVerified()) {
            // The link proves who owns the address. Someone else may have signed up with it and connected their own
            // Google account, which mustn't keep working.
            user.setGoogleSubject(null);
            user.setEmailVerified();
        }
        links.supersedeForNewPassword(user);
        return new Reset(user.getId(), user.getEmail());
    }
}
