package com.java.tms.glossary.exception;

/** Lab 9: no glossary term with the requested spelling. REST answers 404, gRPC answers NOT_FOUND. */
public class GlossaryTermNotFoundException extends RuntimeException {

    public GlossaryTermNotFoundException(String term) {
        super("Glossary term not found: " + term);
    }
}
