package com.fishbowl.spending.auth;

import com.fishbowl.spending.common.ProblemException;
import jakarta.servlet.http.HttpSession;
import java.time.Duration;
import java.time.Instant;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.session.SessionInformation;
import org.springframework.security.core.session.SessionRegistry;
import org.springframework.stereotype.Component;

/** Ends an account's sessions, and tracks how recently a session proved who is using it. */
@Component
class AccountSessions {

    private static final String CONFIRMED_AT = "fishbowl.confirmedAt";
    private static final Duration RECENT = Duration.ofMinutes(10);

    private final SessionRegistry registry;

    AccountSessions(SessionRegistry registry) {
        this.registry = registry;
    }

    /** Signs the user out everywhere, except in the given session if there is one. */
    void end(long userId, String exceptSessionId) {
        registry.getAllSessions(new CurrentUser(userId, null, null), false).stream()
                .filter(session -> !session.getSessionId().equals(exceptSessionId))
                .forEach(SessionInformation::expireNow);
    }

    boolean isEnded(HttpSession session) {
        SessionInformation information = registry.getSessionInformation(session.getId());
        return information == null || information.isExpired();
    }

    /** Call after a login, or when the user proves again that it's them. */
    static void confirmed(HttpSession session) {
        session.setAttribute(CONFIRMED_AT, Instant.now());
    }

    /** Guards changes to how an account is signed in to, in case someone else is at an open session. */
    static void requireRecentConfirmation(HttpSession session) {
        if (!(session.getAttribute(CONFIRMED_AT) instanceof Instant at) || at.isBefore(Instant.now().minus(RECENT))) {
            throw new ProblemException(HttpStatus.FORBIDDEN, "confirm_identity", "Confirm that it's you first");
        }
    }
}
