package com.java.tms.report;

import org.springframework.stereotype.Service;

/**
 * Lab 12: the three documents. Order of work is always: DATA (may fail with 404/409/422) -> RENDER (may fail with 500)
 * -> only then bytes are returned (and, for the receipt, stored).
 */
@Service
public class ReportService {

    static final String RECEIPT_TYPE = "TRANSLATION_RECEIPT";

    private final ReportDataService data;
    private final PdfRenderer renderer;
    private final StoredDocumentService storedDocuments;

    public ReportService(ReportDataService data, PdfRenderer renderer, StoredDocumentService storedDocuments) {
        this.data = data;
        this.renderer = renderer;
        this.storedDocuments = storedDocuments;
    }

    /** Client document, generated on every request (it changes as translations get approved). */
    public byte[] projectConfirmation(Integer projectId) {
        return renderer.render("project-confirmation.ftlx", data.projectConfirmation(projectId));
    }

    /** Administrative list with page numbers and a repeating table header. */
    public byte[] translationsReport() {
        return renderer.render("translations-report.ftlx", data.translationsReport());
    }

    /** Idempotent document: generated at most once per translation, later requests get the stored bytes. */
    public StoredDocumentService.Result translationReceipt(Integer translationId) {
        return storedDocuments.getOrCreate(RECEIPT_TYPE, translationId,
                () -> renderer.render("translation-receipt.ftlx", data.translationReceipt(translationId)));
    }
}
