package com.java.tms.report;

import lombok.RequiredArgsConstructor;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Lab 12: PDF endpoints (access rules are in SecurityConfig).
 * <ul>
 *     <li>{@code GET /api/projects/{id}/confirmation.pdf} - client document, any authenticated user;</li>
 *     <li>{@code GET /api/reports/translations.pdf} - admin list report, ADMIN only;</li>
 *     <li>{@code GET /api/translations/{id}/receipt.pdf} - receipt of an approved translation, stored (idempotent).</li>
 * </ul>
 * A PDF response is built only from complete bytes; an error is a normal JSON error response with an error status.
 */
@RestController
@RequestMapping("/api")
@RequiredArgsConstructor
public class ReportController {

    private final ReportService reportService;

    @GetMapping("/projects/{projectId}/confirmation.pdf")
    public ResponseEntity<byte[]> projectConfirmation(@PathVariable Integer projectId) {
        byte[] pdf = reportService.projectConfirmation(projectId);
        return pdfHeaders(pdf.length, "project-" + projectId + "-confirmation.pdf").body(pdf);
    }

    @GetMapping("/reports/translations.pdf")
    public ResponseEntity<byte[]> translationsReport() {
        byte[] pdf = reportService.translationsReport();
        return pdfHeaders(pdf.length, "translations-report.pdf").body(pdf);
    }

    /**
     * Headers tell WHERE the bytes came from: {@code X-Document-Source: generated} on the first call,
     * {@code stored} on every later one (also after a restart); {@code X-Document-Id} and {@code X-Document-Sha256}
     * stay the same, which is how "the same document, not a new one" is shown.
     */
    @GetMapping("/translations/{translationId}/receipt.pdf")
    public ResponseEntity<byte[]> translationReceipt(@PathVariable Integer translationId) {
        StoredDocumentService.Result result = reportService.translationReceipt(translationId);
        StoredDocument document = result.document();
        return pdfHeaders(document.getContent().length, "translation-" + translationId + "-receipt.pdf")
                .header("X-Document-Id", String.valueOf(document.getId()))
                .header("X-Document-Sha256", document.getSha256())
                .header("X-Document-Created-At", String.valueOf(document.getCreatedAt()))
                .header("X-Document-Source", result.created() ? "generated" : "stored")
                .body(document.getContent());
    }

    private static ResponseEntity.BodyBuilder pdfHeaders(int length, String fileName) {
        return ResponseEntity.ok()
                .contentType(MediaType.APPLICATION_PDF)
                .contentLength(length)
                .header(HttpHeaders.CONTENT_DISPOSITION, ContentDisposition.attachment().filename(fileName).build().toString())
                .header(HttpHeaders.CACHE_CONTROL, "no-store");
    }
}
