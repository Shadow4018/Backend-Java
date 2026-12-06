package com.java.tms.report;

import com.openhtmltopdf.outputdevice.helper.BaseRendererBuilder;
import com.openhtmltopdf.pdfboxout.PdfRendererBuilder;
import jakarta.annotation.PostConstruct;
import org.apache.fontbox.ttf.CmapLookup;
import org.apache.fontbox.ttf.TTFParser;
import org.apache.fontbox.ttf.TrueTypeFont;
import org.apache.pdfbox.io.RandomAccessReadBuffer;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.core.io.Resource;
import org.springframework.core.io.ResourceLoader;
import org.springframework.stereotype.Component;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;

/**
 * Lab 12, task 4: the fonts that are EMBEDDED into every PDF, so Ukrainian text is readable on any computer.
 *
 * <p>A missing or broken font must not be discovered by the first customer who asks for a document, so it is checked
 * when the application STARTS (fail fast): the constructor reads both files (a missing file stops the startup with the
 * name of the file), checks that the regular font really contains the Cyrillic letters, and {@link #verifyRendering()}
 * renders a tiny test PDF through the same pipeline that real documents use.
 */
@Component
public class PdfFonts {

    /** CSS family name used in the templates: {@code font-family: 'DejaVu Sans'}. */
    public static final String FAMILY = "DejaVu Sans";
    /** Letters that a Ukrainian document needs, including the ones missing from Russian: і ї є ґ. */
    static final String CYRILLIC_SAMPLE = "АБВГҐДЕЄЖЗИІЇЙабвгґдеєжзиіїйьюя";

    private static final Logger LOG = LoggerFactory.getLogger(PdfFonts.class);

    private final byte[] regular;
    private final byte[] bold;

    public PdfFonts(ReportProperties properties, ResourceLoader resourceLoader) {
        this.regular = load(resourceLoader, properties.getFontRegular());
        this.bold = load(resourceLoader, properties.getFontBold());
        requireCyrillic(properties.getFontRegular(), regular);
        requireCyrillic(properties.getFontBold(), bold);
    }

    /** Registers both weights; {@code subset=true} embeds only the glyphs that are used (small files). */
    public void register(PdfRendererBuilder builder) {
        builder.useFont(() -> new ByteArrayInputStream(regular), FAMILY, 400, BaseRendererBuilder.FontStyle.NORMAL, true);
        builder.useFont(() -> new ByteArrayInputStream(bold), FAMILY, 700, BaseRendererBuilder.FontStyle.NORMAL, true);
    }

    /** Startup self-test: a real (tiny) PDF with Ukrainian text must be produced. */
    @PostConstruct
    public void verifyRendering() {
        String xhtml = "<html xmlns=\"http://www.w3.org/1999/xhtml\"><head><style>body { font-family: '" + FAMILY + "'; }</style></head>"
                + "<body><p>Перевірка шрифту: " + CYRILLIC_SAMPLE + "</p><p><b>Жирний: " + CYRILLIC_SAMPLE + "</b></p></body></html>";
        try (ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            PdfRendererBuilder builder = new PdfRendererBuilder();
            builder.useFastMode();
            register(builder);
            builder.withHtmlContent(xhtml, null);
            builder.toStream(out);
            builder.run();
            if (!PdfRenderer.looksLikePdf(out.toByteArray())) {
                throw new IllegalStateException("The font self-test did not produce a PDF");
            }
        } catch (Exception e) {
            throw new IllegalStateException("PDF font self-test failed - check app.reports.font-regular/font-bold: " + e.getMessage(), e);
        }
        LOG.info("PDF fonts OK: '{}' regular ({} KB) + bold ({} KB) will be embedded into documents",
                FAMILY, regular.length / 1024, bold.length / 1024);
    }

    private static byte[] load(ResourceLoader loader, String location) {
        Resource resource = loader.getResource(location);
        if (!resource.exists()) {
            throw new IllegalStateException("PDF font not found: " + location
                    + " (app.reports.font-regular / font-bold). Documents with Ukrainian text cannot be produced without it.");
        }
        try (InputStream in = resource.getInputStream()) {
            byte[] bytes = in.readAllBytes();
            if (bytes.length < 1000) {
                throw new IllegalStateException("PDF font file is empty or truncated: " + location);
            }
            return bytes;
        } catch (IOException e) {
            throw new IllegalStateException("PDF font cannot be read: " + location + ": " + e.getMessage(), e);
        }
    }

    /** The file must be a real TrueType font that has a glyph for every Ukrainian letter. */
    private static void requireCyrillic(String location, byte[] font) {
        try (TrueTypeFont ttf = new TTFParser().parse(new RandomAccessReadBuffer(font))) {
            CmapLookup cmap = ttf.getUnicodeCmapLookup();
            for (int i = 0; i < CYRILLIC_SAMPLE.length(); i++) {
                char c = CYRILLIC_SAMPLE.charAt(i);
                if (cmap.getGlyphId(c) == 0) {
                    throw new IllegalStateException("PDF font " + location + " has no glyph for the letter '" + c + "'");
                }
            }
        } catch (IOException e) {
            throw new IllegalStateException("PDF font is not a valid TrueType file: " + location + ": " + e.getMessage(), e);
        }
    }
}
