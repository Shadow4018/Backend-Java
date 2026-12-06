package com.java.tms.report;

import com.java.tms.domain.enums.TranslationStatus;
import com.java.tms.domain.model.Project;
import com.java.tms.domain.model.TextKey;
import com.java.tms.domain.model.Translation;
import com.java.tms.repository.ProjectRepository;
import com.java.tms.repository.TextKeyRepository;
import com.java.tms.repository.TranslationRepository;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Lab 12, task 6 through HTTP: when rendering fails, the client gets a JSON error with status 500 - not a PDF,
 * not a half-empty file - and a failed receipt is not stored (so the next attempt can still succeed).
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class ReportFailureIntegrationTest {

    @MockitoBean
    PdfRenderer renderer;

    @Autowired
    MockMvc mvc;
    @Autowired
    ProjectRepository projects;
    @Autowired
    TextKeyRepository textKeys;
    @Autowired
    TranslationRepository translations;
    @Autowired
    StoredDocumentRepository storedDocuments;

    @AfterEach
    void cleanUp() {
        storedDocuments.deleteAll();
        translations.deleteAll();
        textKeys.deleteAll();
        projects.deleteAll();
    }

    private static org.springframework.test.web.servlet.request.RequestPostProcessor user() {
        return jwt().jwt(t -> t.subject("bob")).authorities(new SimpleGrantedAuthority("ROLE_USER"));
    }

    @Test
    void renderingFailure_isA500Json_notAFile() throws Exception {
        when(renderer.render(anyString(), any())).thenThrow(new ReportGenerationException("boom"));
        Project project = ReportFixtures.project(projects, "Failing project");

        MvcResult result = mvc.perform(get("/api/projects/" + project.getId() + "/confirmation.pdf").with(user()))
                .andExpect(status().isInternalServerError())
                .andExpect(jsonPath("$.status").value(500))
                .andReturn();

        assertThat(result.getResponse().getContentType()).contains("json");
        assertThat(result.getResponse().getContentAsString()).doesNotStartWith("%PDF");
    }

    @Test
    void failedReceipt_isNotStored() throws Exception {
        when(renderer.render(anyString(), any())).thenThrow(new ReportGenerationException("boom"));
        Project project = ReportFixtures.project(projects, "Failing receipt project");
        TextKey key = ReportFixtures.textKey(textKeys, project, "k", "Text");
        Translation approved = ReportFixtures.translation(translations, key, "Текст", TranslationStatus.APPROVED);

        mvc.perform(get("/api/translations/" + approved.getId() + "/receipt.pdf").with(user()))
                .andExpect(status().isInternalServerError());

        assertThat(storedDocuments.count()).isZero();
    }
}
