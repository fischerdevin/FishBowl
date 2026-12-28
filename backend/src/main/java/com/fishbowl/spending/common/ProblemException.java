package com.fishbowl.spending.common;

import org.springframework.http.HttpStatus;

/** A problem with the whole request. The web app chooses what to say and offer from the {@code reason}. */
public class ProblemException extends RuntimeException {

    private final HttpStatus status;
    private final String reason;

    public ProblemException(HttpStatus status, String reason, String message) {
        super(message);
        this.status = status;
        this.reason = reason;
    }

    public HttpStatus getStatus() {
        return status;
    }

    public String getReason() {
        return reason;
    }
}
