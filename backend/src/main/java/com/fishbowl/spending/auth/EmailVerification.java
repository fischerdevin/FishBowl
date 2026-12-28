package com.fishbowl.spending.auth;

import com.fishbowl.spending.auth.EmailLinks.Link;
import com.fishbowl.spending.auth.EmailLinks.Purpose;
import com.fishbowl.spending.common.FieldException;
import com.fishbowl.spending.common.ProblemException;
import java.util.Optional;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Confirms who owns an account's address. An unconfirmed address is replaced right away, which fixes a typo from
 * sign-up. A confirmed one stays until the new one is confirmed, so a typo can't hand the account to a stranger.
 */
@Service
class EmailVerification {

    /** A link to send, once the transaction that made it has committed. */
    record Issued(String email, String token) {
    }

    private final UserRepository users;
    private final EmailLinks links;

    EmailVerification(UserRepository users, EmailLinks links) {
        this.users = users;
        this.links = links;
    }

    /** Replaces any earlier link. Empty if there is nothing to confirm. */
    @Transactional
    public Optional<Issued> issue(long userId) {
        User user = users.lockUnlessPasswordLocked(userId);
        Optional<String> pending = links.pendingEmail(user);
        if (pending.isEmpty() && user.isEmailVerified()) {
            return Optional.empty();
        }
        return Optional.of(replaceLink(user, pending.orElse(user.getEmail())));
    }

    @Transactional
    public Optional<Issued> changeAddress(long userId, String newEmail) {
        User user = users.lockUnlessPasswordLocked(userId);
        String email = SecurityConfig.normalizeEmail(newEmail);
        if (email.equals(user.getEmail())) {
            links.supersede(userId, Purpose.VERIFY_EMAIL);
            return user.isEmailVerified() ? Optional.empty() : Optional.of(replaceLink(user, email));
        }
        if (users.existsByEmail(email)) {
            throw emailTaken();
        }
        if (!user.isEmailVerified()) {
            user.setEmail(email);
            users.saveAndFlush(user);
            links.supersede(userId, Purpose.RESET_PASSWORD);
        }
        return Optional.of(replaceLink(user, email));
    }

    /** Returns the confirmed address that this one replaced, if any, so that its owner can be told. */
    @Transactional
    public Optional<String> confirm(String token) {
        Link link = links.find(Purpose.VERIFY_EMAIL, token);
        User user = users.lockById(link.userId()).orElseThrow(() -> EmailLinks.unusable("invalid"));
        links.use(Purpose.VERIFY_EMAIL, token);
        if (user.isPasswordLocked()) {
            throw EmailLinks.unusable("invalid");
        }
        String oldEmail = user.getEmail();
        boolean moving = !link.email().equals(oldEmail);
        if (moving) {
            if (users.existsByEmail(link.email())) {
                throw emailTakenSinceSent();
            }
            user.setEmail(link.email());
            links.supersede(user.getId(), Purpose.RESET_PASSWORD);
        }
        links.supersede(user.getId(), Purpose.VERIFY_EMAIL);
        user.setEmailVerified();
        users.saveAndFlush(user);
        return moving ? Optional.of(oldEmail) : Optional.empty();
    }

    private Issued replaceLink(User user, String email) {
        links.supersede(user.getId(), Purpose.VERIFY_EMAIL);
        return new Issued(email, links.issue(user.getId(), Purpose.VERIFY_EMAIL, email));
    }

    static FieldException emailTaken() {
        return new FieldException(HttpStatus.CONFLICT, "email", "An account with this email already exists");
    }

    static ProblemException emailTakenSinceSent() {
        return new ProblemException(HttpStatus.CONFLICT, "email_taken", "Another account now uses this address");
    }
}
