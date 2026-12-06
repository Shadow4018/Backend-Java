package com.java.tms.report.doc;

import lombok.Value;

import java.util.List;

/** Lab 12, task 5: print data of the administrative list report. */
@Value
public class TranslationsReportDocument {

    String generatedAt;
    String generatedBy;
    List<Row> rows;
    int total;
    int approved;
    int pending;
    int rejected;

    @Value
    public static class Row {
        int number;
        String project;
        String keyName;
        String language;
        String translator;
        String status;
        String updatedAt;
    }
}
