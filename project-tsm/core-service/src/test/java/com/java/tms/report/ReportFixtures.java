package com.java.tms.report;

import com.java.tms.domain.enums.TranslationStatus;
import com.java.tms.domain.model.Project;
import com.java.tms.domain.model.TextKey;
import com.java.tms.domain.model.Translation;
import com.java.tms.repository.ProjectRepository;
import com.java.tms.repository.TextKeyRepository;
import com.java.tms.repository.TranslationRepository;

/** Small builders of committed test data for the report tests. */
final class ReportFixtures {

    private ReportFixtures() {
    }

    static Project project(ProjectRepository repository, String name) {
        Project project = new Project();
        project.setName(name);
        project.setDescription("Опис проєкту");
        project.setSourceLanguage("en");
        project.setTargetLanguage("uk");
        return repository.save(project);
    }

    static TextKey textKey(TextKeyRepository repository, Project project, String keyName, String sourceText) {
        TextKey key = new TextKey();
        key.setProject(project);
        key.setKeyName(keyName);
        key.setSourceText(sourceText);
        return repository.save(key);
    }

    static Translation translation(TranslationRepository repository, TextKey key, String text, TranslationStatus status) {
        Translation translation = new Translation();
        translation.setTextKey(key);
        translation.setLanguageCode("uk");
        translation.setTranslatedText(text);
        translation.setTranslatorName("alice");
        translation.setStatus(status);
        return repository.save(translation);
    }
}
