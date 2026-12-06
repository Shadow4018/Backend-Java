package com.java.tms.report;

import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;

import static org.assertj.core.api.Assertions.assertThat;

/** Lab 12, task 3: dates and percentages are computed in Java. */
class ReportFormatsTest {

    private ReportFormats formats() {
        ReportProperties properties = new ReportProperties();
        properties.setZone("Europe/Kyiv");
        return new ReportFormats(properties);
    }

    @Test
    void now_carriesTheConfiguredZone() {
        assertThat(formats().now()).matches("\\d{2}\\.\\d{2}\\.\\d{4} \\d{2}:\\d{2} \\(Europe/Kyiv\\)");
    }

    @Test
    void dateTime_isShownInTheReportZone_andNullBecomesADash() {
        assertThat(formats().dateTime(LocalDateTime.of(2026, 12, 5, 10, 0))).matches("\\d{2}\\.\\d{2}\\.\\d{4} \\d{2}:\\d{2}");
        assertThat(formats().dateTime(null)).isEqualTo(ReportFormats.EMPTY);
    }

    @Test
    void percent_usesADecimalCommaAndSurvivesAnEmptyTotal() {
        assertThat(formats().percent(2, 3)).isEqualTo("66,7 %");
        assertThat(formats().percent(0, 0)).isEqualTo("0,0 %");
        assertThat(formats().percent(5, 5)).isEqualTo("100,0 %");
    }

    @Test
    void orDash_replacesEmptyValues() {
        assertThat(formats().orDash(null)).isEqualTo(ReportFormats.EMPTY);
        assertThat(formats().orDash("  ")).isEqualTo(ReportFormats.EMPTY);
        assertThat(formats().orDash("text")).isEqualTo("text");
    }
}
