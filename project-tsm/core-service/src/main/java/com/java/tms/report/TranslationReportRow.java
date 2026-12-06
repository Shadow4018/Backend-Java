package com.java.tms.report;

import com.java.tms.domain.enums.TranslationStatus;

import java.time.LocalDateTime;

/** Lab 12: one database row of the admin list report (read by a JPQL constructor expression, no entities loaded). */
public record TranslationReportRow(Integer id, String projectName, String keyName, String languageCode,
                                   String translatorName, TranslationStatus status, LocalDateTime updatedAt) {
}
