package com.java.tms.glossaryclient;

/**
 * Lab 9: "the glossary service can not answer right now" - connection refused, timeout / exceeded deadline,
 * a 5xx, or any status other than "not found". Turned into HTTP 503 by the global exception handler.
 */
public class GlossaryUnavailableException extends RuntimeException {

    public GlossaryUnavailableException(String message, Throwable cause) {
        super(message, cause);
    }

    public GlossaryUnavailableException(String message) {
        super(message);
    }
}
