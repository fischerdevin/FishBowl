package com.fishbowl.spending.auth;

import com.fishbowl.spending.auth.GoogleFlow.Purpose;
import jakarta.servlet.http.HttpSession;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

/**
 * Google in Settings. The POSTs say what the browser's next visit to {@code /api/auth/oauth2/google} is for.
 * Spring Security handles that visit and the callback from Google, through {@link GoogleSignIn}.
 */
@RestController
@RequestMapping("/api/auth/google")
class GoogleController {

    private final GoogleAccounts google;
    private final Accounts accounts;

    GoogleController(GoogleAccounts google, Accounts accounts) {
        this.google = google;
        this.accounts = accounts;
    }

    @PostMapping("/connect")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void connect(@AuthenticationPrincipal CurrentUser user, HttpSession session) {
        if (accounts.get(user.id()).passwordLocked()) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "This account's sign-in details can't be changed");
        }
        AccountSessions.requireRecentConfirmation(session);
        GoogleFlow.prepare(session, Purpose.CONNECT);
    }

    @PostMapping("/confirm")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void confirm(HttpSession session) {
        GoogleFlow.prepare(session, Purpose.CONFIRM);
    }

    @DeleteMapping
    UserResponse disconnect(@AuthenticationPrincipal CurrentUser user, HttpSession session) {
        AccountSessions.requireRecentConfirmation(session);
        google.disconnect(user.id());
        return accounts.get(user.id());
    }
}
