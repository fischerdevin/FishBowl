package com.fishbowl.spending.common;

import java.time.Duration;

public class TooManyRequestsException extends RuntimeException {

    private final long retryAfterSeconds;

    TooManyRequestsException(Duration retryAfter) {
        super("Too many attempts. Try again later.");
        this.retryAfterSeconds = retryAfter.toSeconds() + 1;
    }

    public long getRetryAfterSeconds() {
        return retryAfterSeconds;
    }
}
