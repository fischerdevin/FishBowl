package com.fishbowl.spending.common;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;
import org.junit.jupiter.api.Test;

class RateLimiterTest {

    private static final RateLimiter.Limit LIMIT = new RateLimiter.Limit("test", 2, Duration.ofMinutes(15));

    private Instant now = Instant.parse("2026-01-01T00:00:00Z");
    private final RateLimiter limiter = new RateLimiter(new Clock() {
        @Override
        public ZoneId getZone() {
            return ZoneOffset.UTC;
        }

        @Override
        public Clock withZone(ZoneId zone) {
            return this;
        }

        @Override
        public Instant instant() {
            return now;
        }
    });

    @Test
    void refusesUntilTheWindowEnds() {
        limiter.acquire(LIMIT, "ana");
        limiter.acquire(LIMIT, "ana");
        now = now.plusSeconds(60);
        assertEquals(841, assertThrows(TooManyRequestsException.class, () -> limiter.acquire(LIMIT, "ana"))
                .getRetryAfterSeconds());
        assertDoesNotThrow(() -> limiter.acquire(LIMIT, "bo"));

        now = now.plusSeconds(14 * 60);
        assertDoesNotThrow(() -> limiter.acquire(LIMIT, "ana"));
    }

    @Test
    void givesAttemptsBack() {
        limiter.acquire(LIMIT, "ana");
        limiter.acquire(LIMIT, "ana");
        limiter.refund(LIMIT, "ana");
        assertDoesNotThrow(() -> limiter.acquire(LIMIT, "ana"));

        limiter.clear(LIMIT, "ana");
        limiter.acquire(LIMIT, "ana");
        assertDoesNotThrow(() -> limiter.acquire(LIMIT, "ana"));
    }
}
