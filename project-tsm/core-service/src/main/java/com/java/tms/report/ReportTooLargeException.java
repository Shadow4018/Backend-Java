package com.java.tms.report;

/** Lab 12, task 5: the report would contain more rows than {@code app.reports.max-rows} -> 422 with a clear message. */
public class ReportTooLargeException extends RuntimeException {

    public ReportTooLargeException(long rows, int maxRows) {
        super("The report is too large: " + rows + " rows, the limit is " + maxRows
                + " (app.reports.max-rows). Narrow the selection or raise the limit.");
    }
}
