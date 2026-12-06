package com.java.tms.report.doc;

import lombok.Value;

import java.util.List;

/** Lab 12, task 3: print data of the client document "project confirmation" (not an entity). All values are ready to print. */
@Value
public class ProjectConfirmationDocument {

    String documentNumber;
    String generatedAt;
    String projectName;
    String description;
    String languagePair;
    String projectStatus;
    List<Line> lines;
    int keysCount;
    int approvedCount;
    int pendingCount;
    int missingCount;
    String coverage;

    @Value
    public static class Line {
        int number;
        String keyName;
        String sourceText;
        String translation;
        String translator;
        String status;
    }
}
