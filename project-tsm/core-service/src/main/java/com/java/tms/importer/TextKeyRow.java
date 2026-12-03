package com.java.tms.importer;

/**
 * One data row of the CSV: {@code projectName,keyName,sourceText,contextNote}.
 *
 * @param lineNumber physical line number in the file (the header is line 1) - used in skip messages
 */
public record TextKeyRow(long lineNumber, String projectName, String keyName, String sourceText, String contextNote) {
}
