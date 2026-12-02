package com.java.tms.controller;

import com.java.tms.domain.model.Project;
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
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Lab 9: the three business actions over HTTP, with the glossary PORTS mocked. "Not found" and "unavailable" reach the
 * client as 404 / 503 in the shared error body - proof that the rest of the application only ever sees the
 * application's own exceptions, whichever adapter is configured.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class GlossaryInsightEndpointTest {

    @Autowired
    private MockMvc mockMvc;
    @Autowired
    private ProjectRepository projectRepository;
    @Autowired
    private TextKeyRepository textKeyRepository;
    @Autowired
    private TranslationRepository translationRepository;

    // Lab 10: the application injects the resilient DECORATORS (@Primary); they are replaced by name, so these
    // tests keep checking only the 404/503 mapping, with no retry/breaker in between
    @MockitoBean(name = "resilientGlossaryLookup")
    private GlossaryLookup glossaryLookup;
    @MockitoBean(name = "resilientGlossaryCatalog")
    private GlossaryCatalog glossaryCatalog;

    private Integer projectId;
    private Integer textKeyId;
    private Integer translationId;

    @BeforeEach
    void createData() {
        Project project = new Project();
        project.setName("Glossary endpoints project");
        project.setSourceLanguage("en");
        project.setTargetLanguage("uk");
        project = projectRepository.save(project);
        projectId = project.getId();

        TextKey textKey = new TextKey();
        textKey.setKeyName("role");
        textKey.setSourceText("Sinner");
        textKey.setProject(project);
        textKey = textKeyRepository.save(textKey);
        textKeyId = textKey.getId();

        Translation translation = new Translation();
        translation.setTextKey(textKey);
        translation.setLanguageCode("uk");
        translation.setTranslatedText("Грішник");
        translation.setTranslatorName("alice");
        translationId = translationRepository.save(translation).getId();
    }

    @Test
    void suggestion_whenTheGlossaryKnowsTheTerm_is200() throws Exception {
        when(glossaryLookup.findByTerm("Sinner")).thenReturn(new GlossaryTermInfo(1, "Sinner", "Грішник", "d"));

        mockMvc.perform(get("/api/text-keys/{id}/glossary-suggestion", textKeyId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.suggestedTranslation").value("Грішник"));
    }

    @Test
    void suggestion_whenTheTermIsMissing_is404() throws Exception {
        when(glossaryLookup.findByTerm("Sinner")).thenThrow(new GlossaryTermNotFoundException("Sinner"));

        mockMvc.perform(get("/api/text-keys/{id}/glossary-suggestion", textKeyId))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404))
                .andExpect(jsonPath("$.error").value("GlossaryTermNotFoundException"));
    }

    @Test
    void suggestion_whenTheGlossaryIsUnavailable_is503() throws Exception {
        when(glossaryLookup.findByTerm("Sinner")).thenThrow(new GlossaryUnavailableException("timeout"));

        mockMvc.perform(get("/api/text-keys/{id}/glossary-suggestion", textKeyId))
                .andExpect(status().isServiceUnavailable())
                .andExpect(jsonPath("$.status").value(503))
                .andExpect(jsonPath("$.error").value("GlossaryUnavailableException"));
    }

    @Test
    void check_translationFollowsTheGlossary_isConsistent() throws Exception {
        when(glossaryLookup.findByTerm("Sinner")).thenReturn(new GlossaryTermInfo(1, "Sinner", "Грішник", null));

        mockMvc.perform(get("/api/translations/{id}/glossary-check", translationId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.consistent").value(true));
    }

    @Test
    void check_whenTheGlossaryIsUnavailable_is503() throws Exception {
        when(glossaryLookup.findByTerm("Sinner")).thenThrow(new GlossaryUnavailableException("down"));

        mockMvc.perform(get("/api/translations/{id}/glossary-check", translationId))
                .andExpect(status().isServiceUnavailable());
    }

    @Test
    void coverage_countsCoveredKeys() throws Exception {
        when(glossaryCatalog.listAll()).thenReturn(List.of(new GlossaryTermInfo(1, "Sinner", "Грішник", null)));

        mockMvc.perform(get("/api/projects/{id}/glossary-coverage", projectId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalKeys").value(1))
                .andExpect(jsonPath("$.coveredKeys").value(1));
    }

    @Test
    void coverage_whenTheGlossaryIsUnavailable_is503() throws Exception {
        when(glossaryCatalog.listAll()).thenThrow(new GlossaryUnavailableException("down"));

        mockMvc.perform(get("/api/projects/{id}/glossary-coverage", projectId))
                .andExpect(status().isServiceUnavailable());
    }
}
