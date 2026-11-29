package com.java.tms.service;

import com.java.tms.domain.dto.GlossaryCheckResponse;
import com.java.tms.domain.dto.GlossaryCoverageResponse;
import com.java.tms.domain.dto.GlossarySuggestionResponse;
import com.java.tms.domain.model.TextKey;
import com.java.tms.domain.model.Translation;
import com.java.tms.glossaryclient.GlossaryCatalog;
import com.java.tms.glossaryclient.GlossaryLookup;
import com.java.tms.glossaryclient.GlossaryTermInfo;
import com.java.tms.repository.ProjectRepository;
import com.java.tms.repository.TextKeyRepository;
import com.java.tms.repository.TranslationRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/**
 * Lab 9: the three business actions in which core-service needs data owned by ANOTHER service (the glossary).
 * The service knows only the ports {@link GlossaryLookup} and {@link GlossaryCatalog} - not REST, not gRPC,
 * not timeouts. It is deliberately NOT {@code @Transactional}: waiting for a remote service must never hold a
 * database transaction open; every repository call below is its own short transaction.
 */
@Service
@RequiredArgsConstructor
public class GlossaryInsightService {

    private final GlossaryLookup glossaryLookup;
    private final GlossaryCatalog glossaryCatalog;
    private final TextKeyRepository textKeyRepository;
    private final TranslationRepository translationRepository;
    private final ProjectRepository projectRepository;

    /** Action 1: "what does the glossary say about this source text?" */
    public GlossarySuggestionResponse suggestFor(Integer textKeyId) {
        TextKey textKey = textKeyRepository.findById(textKeyId)
                .orElseThrow(() -> new IllegalArgumentException("TextKey not found: " + textKeyId));

        GlossaryTermInfo term = glossaryLookup.findByTerm(textKey.getSourceText().trim());

        return new GlossarySuggestionResponse(textKey.getId(), textKey.getKeyName(), textKey.getSourceText(),
                term.translation(), term.description());
    }

    /** Action 2: "does this proposed translation use the glossary's wording?" */
    public GlossaryCheckResponse checkTranslation(Integer translationId) {
        Translation translation = translationRepository.findWithTextKeyById(translationId)
                .orElseThrow(() -> new IllegalArgumentException("Translation not found: " + translationId));
        String sourceText = translation.getTextKey().getSourceText().trim();

        GlossaryTermInfo term = glossaryLookup.findByTerm(sourceText);

        boolean consistent = term.translation().trim()
                .equalsIgnoreCase(translation.getTranslatedText().trim());
        return new GlossaryCheckResponse(translation.getId(), term.term(), term.translation(),
                translation.getTranslatedText(), consistent);
    }

    /** Action 3: "how many text keys of this project does the glossary know?" - ONE remote call for all keys. */
    public GlossaryCoverageResponse coverage(Integer projectId) {
        if (!projectRepository.existsById(projectId)) {
            throw new IllegalArgumentException("Project not found: " + projectId);
        }
        List<TextKey> keys = textKeyRepository.findByProjectIdOrderByIdAsc(projectId);

        Set<String> knownTerms = new HashSet<>();
        for (GlossaryTermInfo term : glossaryCatalog.listAll()) {
            knownTerms.add(normalize(term.term()));
        }

        List<String> uncovered = keys.stream()
                .filter(key -> !knownTerms.contains(normalize(key.getSourceText())))
                .map(TextKey::getKeyName)
                .toList();
        return new GlossaryCoverageResponse(projectId, keys.size(), keys.size() - uncovered.size(), uncovered);
    }

    private static String normalize(String text) {
        return text == null ? "" : text.trim().toLowerCase(Locale.ROOT);
    }
}
