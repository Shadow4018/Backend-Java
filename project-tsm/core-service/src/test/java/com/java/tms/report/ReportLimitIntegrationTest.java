package com.java.tms.report;

import com.java.tms.domain.enums.TranslationStatus;
import com.java.tms.domain.model.Project;
import com.java.tms.domain.model.TextKey;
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
import org.springframework.test.web.servlet.MockMvc;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Lab 12, task 5: more rows than {@code app.reports.max-rows} -> a clear 422 (the limit is 3 here). */
@SpringBootTest(properties = "app.reports.max-rows=3")
@AutoConfigureMockMvc
@ActiveProfiles("test")
class ReportLimitIntegrationTest {

    @Autowired
    MockMvc mvc;
    @Autowired
    ProjectRepository projects;
    @Autowired
    TextKeyRepository textKeys;
    @Autowired
    TranslationRepository translations;

    @AfterEach
    void cleanUp() {
        translations.deleteAll();
        textKeys.deleteAll();
        projects.deleteAll();
    }

    private void createTranslations(int count) {
        Project project = ReportFixtures.project(projects, "Limit project");
        TextKey key = ReportFixtures.textKey(textKeys, project, "k", "Text");
        for (int i = 0; i < count; i++) {
            ReportFixtures.translation(translations, key, "Текст " + i, TranslationStatus.PENDING);
        }
    }

    private static org.springframework.test.web.servlet.request.RequestPostProcessor admin() {
        return jwt().jwt(t -> t.subject("alice")).authorities(new SimpleGrantedAuthority("ROLE_ADMIN"));
    }

    @Test
    void moreRowsThanTheLimit_isAClear422() throws Exception {
        createTranslations(5);

        mvc.perform(get("/api/reports/translations.pdf").with(admin()))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.status").value(422))
                .andExpect(jsonPath("$.message").value(org.hamcrest.Matchers.allOf(
                        org.hamcrest.Matchers.containsString("5 rows"),
                        org.hamcrest.Matchers.containsString("limit is 3"))));
    }

    @Test
    void exactlyTheLimit_isStillAllowed() throws Exception {
        createTranslations(3);

        mvc.perform(get("/api/reports/translations.pdf").with(admin()))
                .andExpect(status().isOk())
                .andExpect(content().contentType("application/pdf"));
    }
}
