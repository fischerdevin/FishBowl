package com.fishbowl.spending.auth;

import com.fishbowl.spending.common.AppLinks;
import com.fishbowl.spending.common.EmailSender;
import com.fishbowl.spending.common.ProblemException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.core.task.TaskExecutor;
import org.springframework.http.HttpStatus;
import org.springframework.mail.MailException;
import org.springframework.stereotype.Component;

/** The wording of the emails about an account. */
@Component
class AccountEmails {

    private static final Logger log = LoggerFactory.getLogger(AccountEmails.class);

    private final EmailSender sender;
    private final AppLinks app;
    private final TaskExecutor executor;

    AccountEmails(EmailSender sender, AppLinks app, @Qualifier("applicationTaskExecutor") TaskExecutor executor) {
        this.sender = sender;
        this.app = app;
        this.executor = executor;
    }

    /** For emails that the response doesn't depend on, including how long it takes. A failure is only logged. */
    void inBackground(String what, Runnable work) {
        executor.execute(() -> {
            try {
                work.run();
            } catch (RuntimeException e) {
                log.warn("Couldn't send the {} email: {}", what, e.toString());
            }
        });
    }

    // The token goes after the #, which browsers never send to a server, so it stays out of logs along the way.

    void sendReset(String email, String token) {
        sender.send(email, "Reset your Fishbowl Spending password", """
                Someone asked to reset the password for your Fishbowl Spending account.

                Choose a new password:
                %s

                This link works once and expires in 30 minutes. If you didn't ask for it, ignore this email and \
                your password stays the same.
                """.formatted(app.to("/reset-password#token=" + token)));
    }

    void sendPasswordChanged(String email) {
        sender.send(email, "Your Fishbowl Spending password was changed", """
                The password for your Fishbowl Spending account was just reset, and every device was signed out.

                Log in with your new password:
                %s

                If this wasn't you, reset your password now:
                %s
                """.formatted(app.to("/login"), app.to("/forgot-password")));
    }

    /** Tells the user straight away if the email can't be sent, since they're waiting for it. */
    void sendVerification(EmailVerification.Issued issued) {
        try {
            sender.send(issued.email(), "Confirm your email for Fishbowl Spending", """
                    Confirm that this is your email address for Fishbowl Spending:
                    %s

                    This link works once and expires in 24 hours. If you don't have a Fishbowl Spending account, \
                    ignore this email.
                    """.formatted(app.to("/verify-email#token=" + issued.token())));
        } catch (MailException e) {
            log.warn("Couldn't send the verification email: {}", e.toString());
            throw new ProblemException(HttpStatus.BAD_GATEWAY, "email_not_sent", "The email couldn't be sent");
        }
    }

    void sendAddressChanged(String oldEmail) {
        sender.send(oldEmail, "Your Fishbowl Spending email was changed", """
                Your Fishbowl Spending account now uses a different email address, so this one no longer signs in \
                to it.

                If this wasn't you, contact whoever runs this copy of Fishbowl Spending as soon as you can.
                """);
    }
}
