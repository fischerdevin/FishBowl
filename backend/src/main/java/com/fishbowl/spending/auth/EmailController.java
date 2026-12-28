package com.fishbowl.spending.auth;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import java.util.Optional;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/** Password reset links, and confirming or changing the account's address. */
@RestController
@RequestMapping("/api/auth")
class EmailController {

    private final PasswordService passwords;
    private final EmailVerification verification;
    private final AccountEmails emails;
    private final AccountSessions sessions;
    private final AuthLimits limits;
    private final Accounts accounts;

    EmailController(PasswordService passwords, EmailVerification verification, AccountEmails emails,
            AccountSessions sessions, AuthLimits limits, Accounts accounts) {
        this.passwords = passwords;
        this.verification = verification;
        this.emails = emails;
        this.sessions = sessions;
        this.limits = limits;
        this.accounts = accounts;
    }

    record EmailRequest(@EmailAddress String email) {
    }

    record ResetRequest(@NotBlank String token, @NewPassword String newPassword) {
    }

    record ConfirmRequest(@NotBlank String token) {
    }

    /** Answers the same way, and as quickly, whether or not the address has an account. */
    @PostMapping("/password-reset")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void requestReset(@Valid @RequestBody EmailRequest body, HttpServletRequest request) {
        limits.beforeResetRequest(body.email(), request.getRemoteAddr());
        emails.inBackground("password reset", () -> passwords.issueReset(body.email())
                .ifPresent(issued -> emails.sendReset(issued.email(), issued.token())));
    }

    @PostMapping("/password-reset/confirm")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void reset(@Valid @RequestBody ResetRequest body, HttpServletRequest request) {
        limits.beforeUsingLink(request.getRemoteAddr());
        PasswordService.Reset reset = passwords.reset(body.token(), body.newPassword());
        sessions.end(reset.userId(), null);
        HttpSession session = request.getSession(false);
        // Otherwise this browser's next request would be refused for having an ended session.
        if (session != null && sessions.isEnded(session)) {
            session.invalidate();
        }
        emails.inBackground("password changed", () -> emails.sendPasswordChanged(reset.email()));
    }

    @PostMapping("/email/resend")
    UserResponse resend(@AuthenticationPrincipal CurrentUser user) {
        limits.beforeVerificationEmail(user.id());
        verification.issue(user.id()).ifPresent(emails::sendVerification);
        return accounts.get(user.id());
    }

    @PutMapping("/email")
    UserResponse changeAddress(
            @AuthenticationPrincipal CurrentUser user, @Valid @RequestBody EmailRequest body, HttpSession session) {
        AccountSessions.requireRecentConfirmation(session);
        limits.beforeVerificationEmail(user.id());
        Optional<EmailVerification.Issued> issued;
        try {
            issued = verification.changeAddress(user.id(), body.email());
        } catch (DataIntegrityViolationException e) {
            // Someone else took the address after the check for it.
            throw EmailVerification.emailTaken();
        }
        issued.ifPresent(emails::sendVerification);
        return accounts.get(user.id());
    }

    /** A POST, so that a mail program previewing the link can't use it up. The link works signed in or not. */
    @PostMapping("/email/confirm")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void confirm(@Valid @RequestBody ConfirmRequest body, HttpServletRequest request) {
        limits.beforeUsingLink(request.getRemoteAddr());
        try {
            verification.confirm(body.token()).ifPresent(oldEmail ->
                    emails.inBackground("address changed", () -> emails.sendAddressChanged(oldEmail)));
        } catch (DataIntegrityViolationException e) {
            throw EmailVerification.emailTakenSinceSent();
        }
    }
}
