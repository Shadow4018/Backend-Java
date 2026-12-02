package com.java.tms.glossaryclient;

/**
 * Lab 10: a {@link GlossaryUnavailableException} that MAY go away by itself - connection refused, a timeout /
 * exceeded deadline, a 5xx or gRPC UNAVAILABLE. ONLY this kind of failure is retried: repeating a request the
 * glossary rejected for good (a 400, 401, gRPC INVALID_ARGUMENT...) would just repeat the same answer.
 */
public class GlossaryTransientException extends GlossaryUnavailableException {

    public GlossaryTransientException(String message, Throwable cause) {
        super(message, cause);
    }

    public GlossaryTransientException(String message) {
        super(message);
    }
}
