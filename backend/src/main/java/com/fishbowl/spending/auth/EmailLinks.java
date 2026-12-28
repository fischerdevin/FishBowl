package com.fishbowl.spending.auth;

import com.fishbowl.spending.common.ProblemException;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.util.Base64;
import java.util.HexFormat;
import java.util.Optional;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

/**
 * The single-use links in emails. Callers hold the lock from {@link UserRepository#lockById}, so everything that
 * decides who can sign in to an account happens one step at a time.
 */
@Repository
class EmailLinks {

    enum Purpose {
        RESET_PASSWORD(30),
        VERIFY_EMAIL(24 * 60);

        private final int minutes;

        Purpose(int minutes) {
            this.minutes = minutes;
        }
    }

    /** {@code problem} is null while the link works. */
    record Link(long id, long userId, String email, String problem) {
    }

    private final JdbcClient db;
    private final SecureRandom random = new SecureRandom();

    EmailLinks(JdbcClient db) {
        this.db = db;
    }

    /** Returns the token to put in the email. It can't be read back later. */
    String issue(long userId, Purpose purpose, String email) {
        db.sql("DELETE FROM email_links WHERE user_id = ? AND expires_at < now() - INTERVAL '30 days'")
                .param(userId).update();
        byte[] bytes = new byte[32];
        random.nextBytes(bytes);
        String token = Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
        db.sql("""
                INSERT INTO email_links (user_id, purpose, token_hash, email, expires_at)
                VALUES (?, ?, ?, ?, now() + make_interval(mins => ?))
                """).params(userId, purpose.name(), hash(token), email, purpose.minutes).update();
        return token;
    }

    /** The link whatever its state, so that its account can be locked before {@link #use}. */
    Link find(Purpose purpose, String token) {
        return db.sql("""
                SELECT id, user_id, email,
                       CASE WHEN used_at IS NOT NULL THEN 'used'
                            WHEN superseded_at IS NOT NULL THEN 'superseded'
                            WHEN expires_at <= now() THEN 'expired' END AS problem
                FROM email_links WHERE token_hash = ? AND purpose = ?
                """).params(hash(token), purpose.name()).query(Link.class).optional()
                .orElseThrow(() -> unusable("invalid"));
    }

    /** Uses up the link as part of the caller's transaction. Of several attempts at once, only one gets past here. */
    void use(Purpose purpose, String token) {
        int used = db.sql("""
                UPDATE email_links SET used_at = now()
                WHERE token_hash = ? AND purpose = ?
                  AND used_at IS NULL AND superseded_at IS NULL AND expires_at > now()
                """).params(hash(token), purpose.name()).update();
        if (used == 0) {
            throw unusable(find(purpose, token).problem());
        }
    }

    void supersede(long userId, Purpose purpose) {
        db.sql("""
                UPDATE email_links SET superseded_at = now()
                WHERE user_id = ? AND purpose = ? AND used_at IS NULL AND superseded_at IS NULL
                """).params(userId, purpose.name()).update();
    }

    /** Stops links that could undo a new password: other resets, and moves to another address. */
    void supersedeForNewPassword(User user) {
        supersede(user.getId(), Purpose.RESET_PASSWORD);
        db.sql("""
                UPDATE email_links SET superseded_at = now()
                WHERE user_id = ? AND purpose = 'VERIFY_EMAIL' AND email <> ?
                  AND used_at IS NULL AND superseded_at IS NULL
                """).params(user.getId(), user.getEmail()).update();
    }

    /** The new address waiting to be confirmed, for an account that keeps its old one until then. */
    Optional<String> pendingEmail(User user) {
        return db.sql("""
                SELECT email FROM email_links
                WHERE user_id = ? AND purpose = 'VERIFY_EMAIL' AND email <> ?
                  AND used_at IS NULL AND superseded_at IS NULL
                ORDER BY id DESC LIMIT 1
                """).params(user.getId(), user.getEmail()).query(String.class).optional();
    }

    static ProblemException unusable(String reason) {
        return new ProblemException(HttpStatus.GONE, reason, "This link no longer works");
    }

    private static String hash(String token) {
        try {
            return HexFormat.of().formatHex(
                    MessageDigest.getInstance("SHA-256").digest(token.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }
}
