package com.java.tms.glossaryclient;

/**
 * Lab 10: the circuit breaker around the glossary is OPEN, so the call was not even attempted ("fail fast").
 * It is the fallback's own exception - different from every runtime error of the adapters - and it is never
 * retried. Turned into HTTP 503 (with a Retry-After hint) by the global exception handler.
 */
public class GlossaryCircuitOpenException extends GlossaryUnavailableException {

    public GlossaryCircuitOpenException(String operation, Throwable cause) {
        super("Glossary service is temporarily disabled by the circuit breaker (" + operation
                + "); it will be tried again soon", cause);
    }
}
