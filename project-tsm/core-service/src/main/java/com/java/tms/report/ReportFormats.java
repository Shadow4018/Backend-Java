package com.java.tms.report;

import org.springframework.stereotype.Component;

import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Locale;

/**
 * Lab 12, task 3: everything that is COMPUTED for a document - dates, the time zone, percentages - is computed here,
 * in Java, and handed to the template as ready strings. Templates only print; they contain no calculations and
 * no time-zone logic.
 */
@Component
public class ReportFormats {

    static final String EMPTY = "\u2014"; // em dash
    private static final Locale UK = Locale.forLanguageTag("uk");
    private static final DateTimeFormatter DATE_TIME = DateTimeFormatter.ofPattern("dd.MM.yyyy HH:mm", UK);

    private final ZoneId zone;

    public ReportFormats(ReportProperties properties) {
        this.zone = ZoneId.of(properties.getZone()); // an unknown zone stops the startup
    }

    /** The moment of generation, e.g. {@code 05.12.2026 14:30 (Europe/Kyiv)}. */
    public String now() {
        return ZonedDateTime.now(zone).format(DATE_TIME) + " (" + zone.getId() + ")";
    }

    /** A database timestamp (stored in the server's zone) shown in the report zone. */
    public String dateTime(LocalDateTime value) {
        if (value == null) {
            return EMPTY;
        }
        return value.atZone(ZoneId.systemDefault()).withZoneSameInstant(zone).format(DATE_TIME);
    }

    /** {@code part} of {@code total} as {@code 66,7 %}. */
    public String percent(long part, long total) {
        double value = total == 0 ? 0.0 : part * 100.0 / total;
        return String.format(UK, "%.1f %%", value);
    }

    public String orDash(String value) {
        return value == null || value.isBlank() ? EMPTY : value;
    }
}
