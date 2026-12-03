package com.java.tms.importer;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import lombok.Getter;
import lombok.Setter;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

/**
 * Lab 11: settings of the CSV import ({@code app.import.*} in application.yml).
 * There are no defaults in the code: a missing or invalid value stops the application at startup.
 */
@Getter
@Setter
@Validated
@ConfigurationProperties(prefix = "app.import")
public class ImportProperties {

    /** Directory with the CSV files. A file name from a request is resolved ONLY inside it. */
    @NotBlank
    private String directory;

    /** Rows read, processed and written in one transaction (task 6: chunk size comes from configuration). */
    @Min(1)
    private int chunkSize;

    /** How many invalid rows may be skipped before the whole import fails (task 8). */
    @Min(0)
    private int skipLimit;

    /** Name under which the import writes createdBy / updatedBy and appears in the history (task 9). */
    @NotBlank
    private String identity;
}
