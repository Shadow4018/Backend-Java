package com.java.tms.report;

import com.openhtmltopdf.pdfboxout.PdfRendererBuilder;
import freemarker.template.TemplateException;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.stereotype.Component;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.StringWriter;
import java.util.Map;

/**
 * Lab 12, tasks 1, 4 and 6: {@code template + data -> XHTML (FreeMarker) -> PDF (openhtmltopdf)}.
 *
 * <p>Task 6: the PDF is produced completely IN MEMORY and returned as {@code byte[]} only after both steps succeeded.
 * Any failure (a template error, an XML error in the page, a renderer error) becomes a
 * {@link ReportGenerationException}; there is no stream that was already partly sent to the client, so the client
 * can never receive a half-empty document - only an error response.
 */
@Component
public class PdfRenderer {

    private final freemarker.template.Configuration templates;
    private final PdfFonts fonts;

    public PdfRenderer(@Qualifier("reportTemplates") freemarker.template.Configuration templates, PdfFonts fonts) {
        this.templates = templates;
        this.fonts = fonts;
    }

    /**
     * @param template name of a file in {@code classpath:/reports/templates}, e.g. {@code translation-receipt.ftlx}
     * @param model    the print DTO; the template reads it as {@code doc}
     */
    public byte[] render(String template, Object model) {
        String xhtml = fillTemplate(template, model);
        return toPdf(template, xhtml);
    }

    private String fillTemplate(String template, Object model) {
        try (StringWriter out = new StringWriter()) {
            templates.getTemplate(template).process(Map.of("doc", model), out);
            return out.toString();
        } catch (IOException | TemplateException | RuntimeException e) {
            throw new ReportGenerationException("Template '" + template + "' failed: " + e.getMessage(), e);
        }
    }

    private byte[] toPdf(String template, String xhtml) {
        try (ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            PdfRendererBuilder builder = new PdfRendererBuilder();
            builder.useFastMode();
            fonts.register(builder);
            builder.withHtmlContent(xhtml, null);
            builder.toStream(out);
            builder.run();
            byte[] pdf = out.toByteArray();
            if (!looksLikePdf(pdf)) {
                throw new ReportGenerationException("Rendering of '" + template + "' produced no valid PDF");
            }
            return pdf;
        } catch (ReportGenerationException e) {
            throw e;
        } catch (Exception e) {
            throw new ReportGenerationException("PDF rendering of '" + template + "' failed: " + e.getMessage(), e);
        }
    }

    static boolean looksLikePdf(byte[] bytes) {
        return bytes != null && bytes.length > 100
                && bytes[0] == '%' && bytes[1] == 'P' && bytes[2] == 'D' && bytes[3] == 'F';
    }
}
