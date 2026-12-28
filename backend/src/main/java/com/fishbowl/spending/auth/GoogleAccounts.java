package com.fishbowl.spending.auth;

import com.fishbowl.spending.common.ProblemException;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Matches Google accounts to Fishbowl accounts, always by Google's permanent id and never by email alone. */
@Service
class GoogleAccounts {

    /** A Google account whose email Google has verified. */
    record Identity(String subject, String email) {
    }

    /** Why Google can't be used, as a code that the web app has a message for. */
    static class Refused extends RuntimeException {

        Refused(String code) {
            super(code);
        }

        String code() {
            return getMessage();
        }
    }

    private final UserRepository users;

    GoogleAccounts(UserRepository users) {
        this.users = users;
    }

    /** The connected account, or a new one if nobody has this email yet. */
    User logIn(Identity google) {
        return users.findByGoogleSubject(google.subject()).orElseGet(() -> create(google));
    }

    private User create(Identity google) {
        if (!users.existsByEmail(google.email())) {
            try {
                return users.saveAndFlush(User.fromGoogle(google.email(), google.subject()));
            } catch (DataIntegrityViolationException e) {
                // Another callback, or a sign-up with this email, got there first.
            }
        }
        return users.findByGoogleSubject(google.subject()).orElseThrow(() -> new Refused("account_exists"));
    }

    @Transactional
    public User connect(long userId, Identity google) {
        User user = users.lockById(userId).orElseThrow(() -> new Refused("failed"));
        if (user.isPasswordLocked()) {
            throw new Refused("locked");
        }
        if (google.subject().equals(user.getGoogleSubject())) {
            return user;
        }
        if (user.getGoogleSubject() != null) {
            throw new Refused("already_connected");
        }
        if (users.findByGoogleSubject(google.subject()).isPresent()) {
            throw new Refused("connected_elsewhere");
        }
        if (!user.isEmailVerified()) {
            // Otherwise someone could sign up with another person's address and keep a way in through their own Google.
            if (!google.email().equals(user.getEmail())) {
                throw new Refused("confirm_email");
            }
            user.setEmailVerified();
        }
        user.setGoogleSubject(google.subject());
        return users.saveAndFlush(user);
    }

    @Transactional(readOnly = true)
    public User confirm(long userId, Identity google) {
        return users.findById(userId).filter(user -> google.subject().equals(user.getGoogleSubject()))
                .orElseThrow(() -> new Refused("different_account"));
    }

    @Transactional
    public void disconnect(long userId) {
        User user = users.lockUnlessPasswordLocked(userId);
        if (user.getPasswordHash() == null) {
            throw new ProblemException(
                    HttpStatus.CONFLICT, "only_sign_in_method", "Set a password before disconnecting Google");
        }
        user.setGoogleSubject(null);
    }
}
