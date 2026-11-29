package com.java.tms.glossaryclient;

/**
 * Lab 9: "the glossary has no such term". The application's own exception: no REST or gRPC type
 * (RestClientException, HttpClientErrorException, StatusRuntimeException...) ever escapes the adapters.
 * Turned into HTTP 404 by the global exception handler.
 */
public class GlossaryTermNotFoundException extends RuntimeException {

    public GlossaryTermNotFoundException(String term) {
        super("Glossary term not found: " + term);
    }
}
