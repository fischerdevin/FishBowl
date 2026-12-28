package com.fishbowl.spending.common;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

/** Counts attempts in fixed windows. Held in memory, like the sessions, so it covers a single API server. */
@Component
public class RateLimiter {

    private static final int CLEAN_UP_AT = 10_000;

    public record Limit(String name, int attempts, Duration window) {
    }

    private record Key(Limit limit, String subject) {
    }

    private record Window(Instant ends, int attempts) {
    }

    private final ConcurrentMap<Key, Window> windows = new ConcurrentHashMap<>();
    private final Clock clock;

    @Autowired
    public RateLimiter() {
        this(Clock.systemUTC());
    }

    RateLimiter(Clock clock) {
        this.clock = clock;
    }

    /** Counts an attempt, or refuses it when the subject has none left. */
    public void acquire(Limit limit, String subject) {
        Instant now = clock.instant();
        if (windows.size() >= CLEAN_UP_AT) {
            windows.values().removeIf(window -> !window.ends().isAfter(now));
        }
        Window window = windows.compute(new Key(limit, subject), (key, current) ->
                current == null || !current.ends().isAfter(now)
                        ? new Window(now.plus(limit.window()), 1)
                        // One over the limit is enough to refuse, so stop counting there.
                        : new Window(current.ends(), Math.min(current.attempts(), limit.attempts()) + 1));
        if (window.attempts() > limit.attempts()) {
            throw new TooManyRequestsException(Duration.between(now, window.ends()));
        }
    }

    /** Gives one attempt back. */
    public void refund(Limit limit, String subject) {
        windows.computeIfPresent(new Key(limit, subject), (key, window) ->
                window.attempts() <= 1 ? null : new Window(window.ends(), window.attempts() - 1));
    }

    /** Forgets the subject's attempts. */
    public void clear(Limit limit, String subject) {
        windows.remove(new Key(limit, subject));
    }

    public void clearAll() {
        windows.clear();
    }
}
