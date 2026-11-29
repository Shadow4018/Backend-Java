package com.java.tms.service;

import com.java.tms.domain.dto.GlossaryCheckResponse;
import com.java.tms.domain.dto.GlossaryCoverageResponse;
import com.java.tms.domain.dto.GlossarySuggestionResponse;
import com.java.tms.domain.model.TextKey;
import com.java.tms.domain.model.Translation;
import com.java.tms.glossaryclient.GlossaryCatalog;
import com.java.tms.glossaryclient.GlossaryLookup;
import com.java.tms.glossaryclient.GlossaryTermInfo;
import com.java.tms.glossaryclient.GlossaryTermNotFoundException;
import com.java.tms.glossaryclient.GlossaryUnavailableException;
import com.java.tms.repository.ProjectRepository;
import com.java.tms.repository.TextKeyRepository;
import com.java.tms.repository.TranslationRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/**
 * Lab 9: the business actions depend only on the ports. Both ports are mocked - nothing here knows whether the
 * real adapter would talk REST or gRPC.
 */
@ExtendWith(MockitoExtension.class)
class GlossaryInsightServiceTest {

    @Mock
    private GlossaryLookup glossaryLookup;
    @Mock
    private GlossaryCatalog glossaryCatalog;
    @Mock
    private TextKeyRepository textKeyRepository;
    @Mock
    private TranslationRepository translationRepository;
    @Mock
    private ProjectRepository projectRepository;
    @InjectMocks
    private GlossaryInsightService service;

    private static TextKey key(int id, String name, String sourceText) {
        TextKey textKey = new TextKey();
        textKey.setId(id);
        textKey.setKeyName(name);
        textKey.setSourceText(sourceText);
        return textKey;
    }

    // ---------- suggestFor ----------

    @Test
    void suggestFor_termKnown_returnsTheGlossaryTranslation() {
        when(textKeyRepository.findById(5)).thenReturn(Optional.of(key(5, "role", "  Sinner ")));
        when(glossaryLookup.findByTerm("Sinner"))
                .thenReturn(new GlossaryTermInfo(1, "Sinner", "Грішник", "Головні герої гри"));

        GlossarySuggestionResponse response = service.suggestFor(5);

        assertThat(response.suggestedTranslation()).isEqualTo("Грішник");
        assertThat(response.keyName()).isEqualTo("role");
        assertThat(response.description()).isEqualTo("Головні герої гри");
    }

    @Test
    void suggestFor_termNotInGlossary_propagatesTheApplicationsOwnNotFound() {
        when(textKeyRepository.findById(5)).thenReturn(Optional.of(key(5, "k", "Unknown")));
        when(glossaryLookup.findByTerm("Unknown")).thenThrow(new GlossaryTermNotFoundException("Unknown"));

        assertThatThrownBy(() -> service.suggestFor(5)).isInstanceOf(GlossaryTermNotFoundException.class);
    }

    @Test
    void suggestFor_glossaryDown_propagatesUnavailable() {
        when(textKeyRepository.findById(5)).thenReturn(Optional.of(key(5, "k", "Sinner")));
        when(glossaryLookup.findByTerm("Sinner")).thenThrow(new GlossaryUnavailableException("down"));

        assertThatThrownBy(() -> service.suggestFor(5)).isInstanceOf(GlossaryUnavailableException.class);
    }

    @Test
    void suggestFor_unknownTextKey_failsBeforeAnyRemoteCall() {
        when(textKeyRepository.findById(404)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.suggestFor(404)).isInstanceOf(IllegalArgumentException.class);
        verifyNoInteractions(glossaryLookup);
    }

    // ---------- checkTranslation ----------

    private Translation translation(String sourceText, String translatedText) {
        Translation translation = new Translation();
        translation.setId(10);
        translation.setTextKey(key(5, "k", sourceText));
        translation.setTranslatedText(translatedText);
        return translation;
    }

    @Test
    void checkTranslation_sameWordingIgnoringCaseAndSpaces_isConsistent() {
        when(translationRepository.findWithTextKeyById(10)).thenReturn(Optional.of(translation("Sinner", " грішник ")));
        when(glossaryLookup.findByTerm("Sinner")).thenReturn(new GlossaryTermInfo(1, "Sinner", "Грішник", null));

        GlossaryCheckResponse response = service.checkTranslation(10);

        assertThat(response.consistent()).isTrue();
        assertThat(response.expectedTranslation()).isEqualTo("Грішник");
    }

    @Test
    void checkTranslation_differentWording_isNotConsistentAndShowsBothSides() {
        when(translationRepository.findWithTextKeyById(10)).thenReturn(Optional.of(translation("Sinner", "Грішна людина")));
        when(glossaryLookup.findByTerm("Sinner")).thenReturn(new GlossaryTermInfo(1, "Sinner", "Грішник", null));

        GlossaryCheckResponse response = service.checkTranslation(10);

        assertThat(response.consistent()).isFalse();
        assertThat(response.expectedTranslation()).isEqualTo("Грішник");
        assertThat(response.actualTranslation()).isEqualTo("Грішна людина");
    }

    @Test
    void checkTranslation_unknownTranslation_failsBeforeAnyRemoteCall() {
        when(translationRepository.findWithTextKeyById(404)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.checkTranslation(404)).isInstanceOf(IllegalArgumentException.class);
        verifyNoInteractions(glossaryLookup);
    }

    // ---------- coverage ----------

    @Test
    void coverage_countsKeysWhoseSourceTextIsAGlossaryTerm_withOneRemoteCall() {
        when(projectRepository.existsById(1)).thenReturn(true);
        when(textKeyRepository.findByProjectIdOrderByIdAsc(1)).thenReturn(List.of(
                key(1, "role", "sinner"), key(2, "greeting", "Hello"), key(3, "mind", " Ego ")));
        when(glossaryCatalog.listAll()).thenReturn(List.of(
                new GlossaryTermInfo(1, "Sinner", "Грішник", null),
                new GlossaryTermInfo(2, "Ego", "Его", null)));

        GlossaryCoverageResponse response = service.coverage(1);

        assertThat(response.totalKeys()).isEqualTo(3);
        assertThat(response.coveredKeys()).isEqualTo(2);
        assertThat(response.uncoveredKeyNames()).containsExactly("greeting");
        verify(glossaryCatalog).listAll(); // once, not once per key
    }

    @Test
    void coverage_unknownProject_failsBeforeAnyRemoteCall() {
        when(projectRepository.existsById(404)).thenReturn(false);

        assertThatThrownBy(() -> service.coverage(404)).isInstanceOf(IllegalArgumentException.class);
        verify(glossaryCatalog, never()).listAll();
    }
}
