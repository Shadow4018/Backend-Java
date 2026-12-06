package com.java.tms.report;

import com.java.tms.audit.AuditorResolver;
import com.java.tms.domain.enums.TranslationStatus;
import com.java.tms.domain.model.Project;
import com.java.tms.domain.model.TextKey;
import com.java.tms.domain.model.Translation;
import com.java.tms.exception.ConflictException;
import com.java.tms.exception.ResourceNotFoundException;
import com.java.tms.repository.ProjectRepository;
import com.java.tms.repository.TextKeyRepository;
import com.java.tms.repository.TranslationRepository;
import com.java.tms.report.doc.ProjectConfirmationDocument;
import com.java.tms.report.doc.TranslationReceiptDocument;
import com.java.tms.report.doc.TranslationsReportDocument;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * Lab 12, task 3: turns entities into PRINT DTOs. All decisions and calculations of a document live here (and in
 * {@link ReportFormats}): which translation counts, totals, percentages, dates in the report time zone, status
 * captions. The FreeMarker templates only print what they are given. Read-only transactions keep lazy associations
 * usable while the DTO is built; the DTO itself holds only strings and numbers.
 */
@Service
@RequiredArgsConstructor
public class ReportDataService {

    private final ProjectRepository projectRepository;
    private final TextKeyRepository textKeyRepository;
    private final TranslationRepository translationRepository;
    private final ReportFormats formats;
    private final ReportProperties properties;

    @Transactional(readOnly = true)
    public ProjectConfirmationDocument projectConfirmation(Integer projectId) {
        Project project = projectRepository.findById(projectId)
                .orElseThrow(() -> new ResourceNotFoundException("Project not found: " + projectId));
        List<TextKey> keys = textKeyRepository.findByProjectIdOrderByIdAsc(projectId);
        Map<Integer, List<Translation>> byKey = translationRepository.findAllByProjectId(projectId).stream()
                .collect(Collectors.groupingBy(t -> t.getTextKey().getId()));

        List<ProjectConfirmationDocument.Line> lines = new ArrayList<>();
        int approved = 0;
        int pending = 0;
        int missing = 0;
        int number = 1;
        for (TextKey key : keys) {
            List<Translation> translations = byKey.getOrDefault(key.getId(), List.of());
            Translation accepted = translations.stream()
                    .filter(t -> t.getStatus() == TranslationStatus.APPROVED).findFirst().orElse(null);
            String status;
            if (accepted != null) {
                approved++;
                status = "Затверджено";
            } else if (translations.stream().anyMatch(t -> t.getStatus() == TranslationStatus.PENDING)) {
                pending++;
                status = "На розгляді";
            } else {
                missing++;
                status = "Немає перекладу";
            }
            lines.add(new ProjectConfirmationDocument.Line(number++, key.getKeyName(), key.getSourceText(),
                    accepted == null ? ReportFormats.EMPTY : accepted.getTranslatedText(),
                    accepted == null ? ReportFormats.EMPTY : accepted.getTranslatorName(),
                    status));
        }

        return new ProjectConfirmationDocument(
                String.format("PRJ-%06d", project.getId()),
                formats.now(),
                project.getName(),
                formats.orDash(project.getDescription()),
                project.getSourceLanguage() + " \u2192 " + project.getTargetLanguage(),
                project.getStatus().name(),
                lines,
                keys.size(), approved, pending, missing,
                formats.percent(approved, keys.size()));
    }

    /** Task 5: refuses (422) to build a report that is bigger than {@code app.reports.max-rows}. */
    @Transactional(readOnly = true)
    public TranslationsReportDocument translationsReport() {
        long total = translationRepository.count();
        if (total > properties.getMaxRows()) {
            throw new ReportTooLargeException(total, properties.getMaxRows());
        }

        List<TranslationsReportDocument.Row> rows = new ArrayList<>();
        int approved = 0;
        int pending = 0;
        int rejected = 0;
        int number = 1;
        for (TranslationReportRow row : translationRepository.findReportRows()) {
            switch (row.status()) {
                case APPROVED -> approved++;
                case PENDING -> pending++;
                case REJECTED -> rejected++;
            }
            rows.add(new TranslationsReportDocument.Row(number++, row.projectName(), row.keyName(), row.languageCode(),
                    row.translatorName(), statusCaption(row.status()), formats.dateTime(row.updatedAt())));
        }
        return new TranslationsReportDocument(formats.now(), AuditorResolver.currentAuditor(), rows,
                rows.size(), approved, pending, rejected);
    }

    /** Tasks 7-8: a receipt exists only for an APPROVED translation (its content is final). */
    @Transactional(readOnly = true)
    public TranslationReceiptDocument translationReceipt(Integer translationId) {
        Translation translation = translationRepository.findWithTextKeyById(translationId)
                .orElseThrow(() -> new ResourceNotFoundException("Translation not found: " + translationId));
        if (translation.getStatus() != TranslationStatus.APPROVED) {
            throw new ConflictException("A receipt can be issued only for an APPROVED translation; translation "
                    + translationId + " is " + translation.getStatus());
        }
        TextKey key = translation.getTextKey();
        return new TranslationReceiptDocument(
                String.format("TR-%06d", translation.getId()),
                formats.now(),
                key.getProject().getName(),
                key.getKeyName(),
                key.getSourceText(),
                translation.getLanguageCode(),
                translation.getTranslatedText(),
                translation.getTranslatorName(),
                formats.orDash(translation.getComment()),
                formats.dateTime(translation.getUpdatedAt()),
                translation.getUpdatedBy());
    }

    private static String statusCaption(TranslationStatus status) {
        return switch (status) {
            case APPROVED -> "Затверджено";
            case PENDING -> "На розгляді";
            case REJECTED -> "Відхилено";
        };
    }
}
