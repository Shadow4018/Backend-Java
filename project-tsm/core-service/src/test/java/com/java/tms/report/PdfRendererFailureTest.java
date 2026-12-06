package com.java.tms.report;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;

import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Lab 12, task 6: every kind of failure while building a document ends in {@link ReportGenerationException} -
 * there is no way to get a "partial" byte array out of the renderer.
 */
@SpringBootTest
@ActiveProfiles("test")
class PdfRendererFailureTest {

    @Autowired
    PdfRenderer renderer;

    @Test
    void missingTemplate_failsInsteadOfProducingAFile() {
        assertThatThrownBy(() -> renderer.render("no-such-template.ftlx", new Object()))
                .isInstanceOf(ReportGenerationException.class)
                .hasMessageContaining("no-such-template.ftlx");
    }

    @Test
    void unknownVariableInATemplate_failsInsteadOfPrintingABlank() {
        assertThatThrownBy(() -> renderer.render("broken-variable.ftlx", new Object()))
                .isInstanceOf(ReportGenerationException.class)
                .hasMessageContaining("broken-variable.ftlx");
    }

    @Test
    void malformedXhtml_failsInsteadOfProducingAHalfEmptyPdf() {
        assertThatThrownBy(() -> renderer.render("broken-xml.ftlx", new Object()))
                .isInstanceOf(ReportGenerationException.class);
    }
}
