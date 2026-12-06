package com.java.tms.report;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import lombok.Getter;
import lombok.Setter;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

/** Lab 12: settings of the PDF reports ({@code app.reports.*}). No defaults in code: a missing value stops the startup. */
@Getter
@Setter
@Validated
@ConfigurationProperties(prefix = "app.reports")
public class ReportProperties {

    /** Time zone of the dates printed in documents, e.g. {@code Europe/Kyiv}. */
    @NotBlank
    private String zone;

    /** The admin list report refuses to render more rows than this (task 5). */
    @Min(1)
    private int maxRows;

    /** Spring resource location of the regular font (embedded into every PDF). */
    @NotBlank
    private String fontRegular;

    /** Spring resource location of the bold font. */
    @NotBlank
    private String fontBold;
}
