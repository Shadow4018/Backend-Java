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
import org.springframework.http.MediaType;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Lab 12 end to end: REST -> data DTO -> FreeMarker -> openhtmltopdf -> bytes, read back with PDFBox.
 * Not {@code @Transactional}: the stored receipt must really be committed to prove idempotency.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class ReportIntegrationTest {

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

    static RequestPostProcessor admin() {
        return jwt().jwt(t -> t.subject("alice")).authorities(new SimpleGrantedAuthority("ROLE_ADMIN"));
    }

    static RequestPostProcessor user() {
        return jwt().jwt(t -> t.subject("bob")).authorities(new SimpleGrantedAuthority("ROLE_USER"));
    }

    @AfterEach
    void cleanUp() {
        storedDocuments.deleteAll();
        translations.deleteAll();
        textKeys.deleteAll();
        projects.deleteAll();
    }

    private byte[] pdf(MvcResult result) throws Exception {
        return result.getResponse().getContentAsByteArray();
    }

    // ---------------------------------------------------------------- client document (tasks 2-4)

    @Test
    void projectConfirmation_isAPdf_withReadableUkrainianText_andAnEmbeddedFont() throws Exception {
        String name = "Проєкт " + UUID.randomUUID().toString().substring(0, 8);
        Project project = ReportFixtures.project(projects, name);
        TextKey greeting = ReportFixtures.textKey(textKeys, project, "home.greeting", "Hello");
        TextKey farewell = ReportFixtures.textKey(textKeys, project, "home.farewell", "Goodbye");
        ReportFixtures.translation(translations, greeting, "Привіт, їжак ґанок", TranslationStatus.APPROVED);
        ReportFixtures.translation(translations, farewell, "Бувай", TranslationStatus.PENDING);

        MvcResult result = mvc.perform(get("/api/projects/" + project.getId() + "/confirmation.pdf").with(user()))
                .andExpect(status().isOk())
                .andExpect(header().string("Content-Type", MediaType.APPLICATION_PDF_VALUE))
                .andExpect(header().string("Content-Disposition", org.hamcrest.Matchers.containsString("project-" + project.getId() + "-confirmation.pdf")))
                .andReturn();

        byte[] bytes = pdf(result);
        assertThat(new String(bytes, 0, 4)).isEqualTo("%PDF");
        String text = PdfTestSupport.text(bytes);
        assertThat(text).contains("Підтвердження проєкту", name, "home.greeting", "Привіт, їжак ґанок");
        assertThat(text).contains("Затверджено", "На розгляді");
        assertThat(text).contains("50,0 %"); // 1 of 2 keys approved - computed in Java
        assertThat(PdfTestSupport.embeddedFonts(bytes)).isNotEmpty().allMatch(font -> font.contains("DejaVu"));
    }

    @Test
    void projectConfirmation_needsLogin_andUnknownProjectIs404() throws Exception {
        mvc.perform(get("/api/projects/1/confirmation.pdf")).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/projects/987654/confirmation.pdf").with(user())).andExpect(status().isNotFound());
    }

    // ---------------------------------------------------------------- admin report (task 5)

    @Test
    void adminReport_hasPageNumbers_andTheTableHeaderOnEveryPage() throws Exception {
        Project project = ReportFixtures.project(projects, "Report " + UUID.randomUUID().toString().substring(0, 8));
        TextKey key = ReportFixtures.textKey(textKeys, project, "k.one", "One");
        for (int i = 1; i <= 120; i++) {
            ReportFixtures.translation(translations, key, "Переклад " + i, i % 3 == 0 ? TranslationStatus.APPROVED : TranslationStatus.PENDING);
        }

        MvcResult result = mvc.perform(get("/api/reports/translations.pdf").with(admin()))
                .andExpect(status().isOk())
                .andExpect(header().string("Content-Type", MediaType.APPLICATION_PDF_VALUE))
                .andReturn();

        byte[] bytes = pdf(result);
        int pages = PdfTestSupport.pages(bytes);
        String text = PdfTestSupport.text(bytes);
        assertThat(pages).isGreaterThan(1);
        assertThat(text).contains("Звіт про переклади", "Усього 120");
        assertThat(text).doesNotContain("#"); // a '#' would mean a letter missing from the font (e.g. in the page number box)
        assertThat(text).contains("Сторінка 1 з " + pages, "Сторінка " + pages + " з " + pages);
        // the column title "Перекладач" is printed in the header of the table on EVERY page
        assertThat(PdfTestSupport.count(text, "Перекладач")).isGreaterThanOrEqualTo(pages);
    }

    @Test
    void adminReport_isAdminOnly() throws Exception {
        mvc.perform(get("/api/reports/translations.pdf")).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/reports/translations.pdf").with(user())).andExpect(status().isForbidden());
    }

    // ---------------------------------------------------------------- stored receipt (tasks 7-8)

    @Test
    void receipt_isGeneratedOnce_thenTheStoredDocumentIsReturned() throws Exception {
        Project project = ReportFixtures.project(projects, "Receipt " + UUID.randomUUID().toString().substring(0, 8));
        TextKey key = ReportFixtures.textKey(textKeys, project, "pay.button", "Pay now");
        Translation approved = ReportFixtures.translation(translations, key, "Сплатити зараз", TranslationStatus.APPROVED);
        String url = "/api/translations/" + approved.getId() + "/receipt.pdf";

        MvcResult first = mvc.perform(get(url).with(user()))
                .andExpect(status().isOk())
                .andExpect(header().string("X-Document-Source", "generated"))
                .andReturn();
        MvcResult second = mvc.perform(get(url).with(user()))
                .andExpect(status().isOk())
                .andExpect(header().string("X-Document-Source", "stored"))
                .andReturn();

        // the SAME document: same bytes, same id, same checksum - nothing was rendered the second time
        assertThat(pdf(second)).isEqualTo(pdf(first));
        assertThat(second.getResponse().getHeader("X-Document-Id")).isEqualTo(first.getResponse().getHeader("X-Document-Id"));
        assertThat(second.getResponse().getHeader("X-Document-Sha256")).isEqualTo(first.getResponse().getHeader("X-Document-Sha256"));
        assertThat(storedDocuments.count()).isEqualTo(1);

        String text = PdfTestSupport.text(pdf(first));
        assertThat(text).contains("Квитанція про затвердження перекладу", "pay.button", "Сплатити зараз", "TR-");
    }

    @Test
    void receipt_ofANotApprovedTranslation_is409_andNothingIsStored() throws Exception {
        Project project = ReportFixtures.project(projects, "Pending " + UUID.randomUUID().toString().substring(0, 8));
        TextKey key = ReportFixtures.textKey(textKeys, project, "k", "Text");
        Translation pending = ReportFixtures.translation(translations, key, "Текст", TranslationStatus.PENDING);

        mvc.perform(get("/api/translations/" + pending.getId() + "/receipt.pdf").with(user()))
                .andExpect(status().isConflict());
        assertThat(storedDocuments.count()).isZero();
    }

    @Test
    void receipt_unknownTranslationIs404_andNeedsLogin() throws Exception {
        mvc.perform(get("/api/translations/987654/receipt.pdf").with(user())).andExpect(status().isNotFound());
        mvc.perform(get("/api/translations/1/receipt.pdf")).andExpect(status().isUnauthorized());
    }
}
