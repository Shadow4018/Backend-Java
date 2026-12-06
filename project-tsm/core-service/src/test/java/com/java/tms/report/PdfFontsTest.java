package com.java.tms.report;

import org.junit.jupiter.api.Test;
import org.springframework.core.io.DefaultResourceLoader;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** Lab 12, task 4: the font is checked when the application starts. */
class PdfFontsTest {

    private static ReportProperties properties(String regular, String bold) {
        ReportProperties properties = new ReportProperties();
        properties.setZone("Europe/Kyiv");
        properties.setMaxRows(10);
        properties.setFontRegular(regular);
        properties.setFontBold(bold);
        return properties;
    }

    @Test
    void realFonts_areLoaded_andARealPdfCanBeRendered() {
        PdfFonts fonts = new PdfFonts(properties("classpath:fonts/DejaVuSans.ttf", "classpath:fonts/DejaVuSans-Bold.ttf"),
                new DefaultResourceLoader());

        assertThatCode(fonts::verifyRendering).doesNotThrowAnyException();
    }

    @Test
    void missingFont_stopsTheStartup_andNamesTheFile() {
        assertThatThrownBy(() -> new PdfFonts(
                properties("classpath:fonts/NoSuchFont.ttf", "classpath:fonts/DejaVuSans-Bold.ttf"),
                new DefaultResourceLoader()))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("PDF font not found")
                .hasMessageContaining("NoSuchFont.ttf");
    }

    @Test
    void notAFontFile_isRejected() {
        // a real, existing, big enough file - but plain text, not a TrueType font
        assertThatThrownBy(() -> new PdfFonts(
                properties("classpath:fonts/LICENSE-DejaVu.txt", "classpath:fonts/DejaVuSans-Bold.ttf"),
                new DefaultResourceLoader()))
                .isInstanceOf(IllegalStateException.class);
    }

    @Test
    void cyrillicSample_containsTheUkrainianLetters() {
        assertThat(PdfFonts.CYRILLIC_SAMPLE).contains("і", "ї", "є", "ґ");
    }
}
