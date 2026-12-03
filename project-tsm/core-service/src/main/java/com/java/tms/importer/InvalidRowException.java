package com.java.tms.importer;

/** A row broke a validation rule. The step is configured to SKIP it (up to the skip limit) instead of failing. */
public class InvalidRowException extends RuntimeException {

    private final long lineNumber;

    public InvalidRowException(long lineNumber, String reason) {
        super(reason);
        this.lineNumber = lineNumber;
    }

    public long getLineNumber() {
        return lineNumber;
    }
}
