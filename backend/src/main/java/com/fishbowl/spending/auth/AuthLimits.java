package com.fishbowl.spending.auth;

import com.fishbowl.spending.common.RateLimiter;
import com.fishbowl.spending.common.RateLimiter.Limit;
import java.time.Duration;
import org.springframework.stereotype.Component;

/** How often people can try passwords and have emails sent. */
@Component
class AuthLimits {

    private static final Limit LOGIN = new Limit("login", 10, Duration.ofMinutes(15));
    private static final Limit LOGIN_BY_ADDRESS = new Limit("login-ip", 50, Duration.ofMinutes(15));
    private static final Limit SIGN_UP = new Limit("sign-up", 20, Duration.ofHours(1));
    private static final Limit RESET = new Limit("reset", 5, Duration.ofHours(1));
    private static final Limit RESET_BY_ADDRESS = new Limit("reset-ip", 20, Duration.ofHours(1));
    private static final Limit LINK = new Limit("link-ip", 50, Duration.ofHours(1));
    private static final Limit VERIFICATION = new Limit("verification", 5, Duration.ofHours(1));

    private final RateLimiter limiter;

    AuthLimits(RateLimiter limiter) {
        this.limiter = limiter;
    }

    /** Counted per account and network address, so that an attacker elsewhere can't lock the owner out. */
    void beforePassword(String email, String ip) {
        limiter.acquire(LOGIN_BY_ADDRESS, ip);
        limiter.acquire(LOGIN, loginKey(email, ip));
    }

    /** Only wrong passwords use up attempts. */
    void passwordAccepted(String email, String ip) {
        limiter.refund(LOGIN_BY_ADDRESS, ip);
        limiter.clear(LOGIN, loginKey(email, ip));
    }

    void beforeSignUp(String ip) {
        limiter.acquire(SIGN_UP, ip);
    }

    /** The same for every address, so that being refused doesn't reveal which ones have accounts. */
    void beforeResetRequest(String email, String ip) {
        limiter.acquire(RESET_BY_ADDRESS, ip);
        limiter.acquire(RESET, SecurityConfig.normalizeEmail(email));
    }

    void beforeUsingLink(String ip) {
        limiter.acquire(LINK, ip);
    }

    void beforeVerificationEmail(long userId) {
        limiter.acquire(VERIFICATION, String.valueOf(userId));
    }

    private static String loginKey(String email, String ip) {
        String normalized = SecurityConfig.normalizeEmail(email);
        // Longer than any real address, so don't let it fill the memory.
        return ip + ' ' + normalized.substring(0, Math.min(normalized.length(), 254));
    }
}
