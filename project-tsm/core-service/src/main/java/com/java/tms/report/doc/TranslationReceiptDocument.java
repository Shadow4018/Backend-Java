package com.java.tms.report.doc;

import lombok.Value;

/** Lab 12, tasks 7-8: print data of the receipt for an approved translation (the stored, idempotent document). */
@Value
public class TranslationReceiptDocument {

    String receiptNumber;
    String generatedAt;
    String project;
    String keyName;
    String sourceText;
    String languageCode;
    String translatedText;
    String translator;
    String comment;
    String approvedAt;
    String approvedBy;
}
