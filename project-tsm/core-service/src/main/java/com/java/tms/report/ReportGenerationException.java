package com.java.tms.report;

/**
 * Lab 12, task 6: a template or the PDF renderer failed. The caller gets an error response (500), never a file:
 * the PDF is built completely in memory and handed out only after it succeeded.
 */
public class ReportGenerationException extends RuntimeException {

    public ReportGenerationException(String message, Throwable cause) {
        super(message, cause);
    }

    public ReportGenerationException(String message) {
        super(message);
    }
}
