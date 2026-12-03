package com.java.tms.importer;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.java.tms.domain.model.Project;
import com.java.tms.domain.model.TextKey;
import com.java.tms.history.AuditHistoryService;
import com.java.tms.history.RevisionResponse;
import com.java.tms.repository.ProjectRepository;
import com.java.tms.repository.TextKeyRepository;
import com.java.tms.repository.TranslationRepository;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Lab 11, tasks 6-12 end to end: REST -> async Spring Batch job -> database -> status endpoint -> history.
 * Not {@code @Transactional}: the job runs on its own thread and commits chunk by chunk.
 * Chunk size 2 and skip limit 5 are set here to prove they really come from the configuration.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class ImportIntegrationTest {

    static Path importDir;

    @DynamicPropertySource
    static void properties(DynamicPropertyRegistry registry) {
        try {
            importDir = Files.createTempDirectory("tms-import-test");
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        registry.add("app.import.directory", () -> importDir.toString());
        registry.add("app.import.chunk-size", () -> "2");
        registry.add("app.import.skip-limit", () -> "5");
    }

    @Autowired
    MockMvc mvc;
    @Autowired
    ObjectMapper objectMapper;
    @Autowired
    ProjectRepository projects;
    @Autowired
    TextKeyRepository textKeys;
    @Autowired
    TranslationRepository translations;
    @Autowired
    AuditHistoryService history;

    String projectName;

    static RequestPostProcessor admin() {
        return jwt().jwt(t -> t.subject("alice")).authorities(new SimpleGrantedAuthority("ROLE_ADMIN"));
    }

    static RequestPostProcessor user() {
        return jwt().jwt(t -> t.subject("bob")).authorities(new SimpleGrantedAuthority("ROLE_USER"));
    }

    @BeforeEach
    void setUp() {
        projectName = "Import " + UUID.randomUUID();
        Project project = new Project();
        project.setName(projectName);
        project.setSourceLanguage("en");
        project.setTargetLanguage("uk");
        projects.save(project);
    }

    @AfterEach
    void cleanUp() {
        translations.deleteAll();
        textKeys.deleteAll();
        projects.deleteAll();
    }

    private String writeCsv(String... dataRows) throws IOException {
        String name = "import-" + UUID.randomUUID() + ".csv";
        String content = "projectName,keyName,sourceText,contextNote\n"
                + String.join("\n", dataRows).replace("{P}", projectName) + "\n";
        Files.writeString(importDir.resolve(name), content);
        return name;
    }

    private long start(String file, boolean force) throws Exception {
        String body = mvc.perform(post("/api/imports/text-keys").param("file", file)
                        .param("force", String.valueOf(force)).with(admin()))
                .andExpect(status().isAccepted())
                .andExpect(jsonPath("$.executionId").isNumber())
                .andReturn().getResponse().getContentAsString();
        return objectMapper.readTree(body).get("executionId").asLong();
    }

    private JsonNode executionStatus(long executionId) throws Exception {
        String body = mvc.perform(get("/api/imports/" + executionId).with(admin()))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        return objectMapper.readTree(body);
    }

    private JsonNode awaitFinished(long executionId) {
        await().atMost(Duration.ofSeconds(30)).pollInterval(Duration.ofMillis(200)).until(() -> {
            String state = executionStatus(executionId).get("status").asText();
            return !List.of("STARTING", "STARTED", "STOPPING").contains(state);
        });
        try {
            return executionStatus(executionId);
        } catch (Exception e) {
            throw new IllegalStateException(e);
        }
    }

    @Test
    void fullScenario_create_skip_rejectRepeat_forceRerun_update() throws Exception {
        String file = writeCsv(
                "{P},k.one,One,",                // line 2: new
                "{P},k.two,Two,note",            // line 3: new
                ",k.bad,No project,",            // line 4: invalid (empty project)
                "{P},k.three,Three,",            // line 5: new
                "{P},k.two,Two again,",          // line 6: duplicate of line 3 -> skipped
                "{P},bad key,Text,",             // line 7: invalid key name
                "{P},k.short");                  // line 8: 2 columns -> parse error -> skipped

        // 1) first import: 202 + counters
        long first = start(file, false);
        JsonNode done = awaitFinished(first);
        assertThat(done.get("status").asText()).isEqualTo("COMPLETED");
        assertThat(done.get("write").asLong()).isEqualTo(3);
        assertThat(done.get("filter").asLong()).isZero();
        assertThat(done.get("skip").asLong()).isEqualTo(4);
        assertThat(done.get("read").asLong()).isGreaterThanOrEqualTo(6);
        assertThat(done.get("startedBy").asText()).isEqualTo("alice");
        assertThat(done.get("fileName").asText()).isEqualTo(file);

        // 2) the import's OWN identity is in the audit fields and in the history (task 9)
        Integer projectId = projects.findAll().stream().filter(p -> p.getName().equals(projectName)).findFirst().orElseThrow().getId();
        TextKey one = textKeys.findFirstByProjectIdAndKeyName(projectId, "k.one").orElseThrow();
        assertThat(one.getCreatedBy()).isEqualTo("import-job");
        assertThat(one.getUpdatedBy()).isEqualTo("import-job");
        assertThat(textKeys.findFirstByProjectIdAndKeyName(projectId, "k.two").orElseThrow().getSourceText()).isEqualTo("Two");
        List<RevisionResponse> revisions = history.history("text-keys", one.getId());
        assertThat(revisions).extracting(RevisionResponse::changedBy).containsExactly("import-job");

        // 3) the same file again -> 409 (task 11)
        mvc.perform(post("/api/imports/text-keys").param("file", file).with(admin()))
                .andExpect(status().isConflict());

        // 4) deliberate re-run: everything is unchanged -> all 3 valid rows are FILTERED, nothing is written
        JsonNode rerun = awaitFinished(start(file, true));
        assertThat(rerun.get("status").asText()).isEqualTo("COMPLETED");
        assertThat(rerun.get("write").asLong()).isZero();
        assertThat(rerun.get("filter").asLong()).isEqualTo(3);

        // 5) a changed file (new content = new hash): one row updated, one unchanged, one new
        String changed = writeCsv("{P},k.one,One CHANGED,", "{P},k.two,Two,note", "{P},k.four,Four,");
        JsonNode update = awaitFinished(start(changed, false));
        assertThat(update.get("write").asLong()).isEqualTo(2);
        assertThat(update.get("filter").asLong()).isEqualTo(1);
        assertThat(update.get("skip").asLong()).isZero();
        assertThat(textKeys.findFirstByProjectIdAndKeyName(projectId, "k.one").orElseThrow().getSourceText()).isEqualTo("One CHANGED");
        assertThat(history.history("text-keys", one.getId())).extracting(RevisionResponse::type).containsExactly("ADD", "MOD");
    }

    @Test
    void tooManyInvalidRows_failTheImport() throws Exception {
        // skip limit is 5: six broken rows -> FAILED, the file is not silently swallowed
        String file = writeCsv(",a,x,", ",b,x,", ",c,x,", ",d,x,", ",e,x,", ",f,x,", "{P},ok,Fine,");
        JsonNode result = awaitFinished(start(file, false));
        assertThat(result.get("status").asText()).isEqualTo("FAILED");
    }

    @Test
    void pathTraversal_isRejected() throws Exception {
        for (String name : List.of("../application.yml", "..%2Fx.csv", "/etc/passwd", "sub/x.csv", "x.txt")) {
            mvc.perform(post("/api/imports/text-keys").param("file", name).with(admin()))
                    .andExpect(status().isBadRequest());
        }
    }

    @Test
    void missingFile_is404_and_unknownExecution_is404() throws Exception {
        mvc.perform(post("/api/imports/text-keys").param("file", "nope.csv").with(admin()))
                .andExpect(status().isNotFound());
        mvc.perform(get("/api/imports/999999").with(admin())).andExpect(status().isNotFound());
    }

    @Test
    void importAndHistory_areAdminOnly() throws Exception {
        mvc.perform(post("/api/imports/text-keys").param("file", "x.csv")).andExpect(status().isUnauthorized());
        mvc.perform(post("/api/imports/text-keys").param("file", "x.csv").with(user())).andExpect(status().isForbidden());
        mvc.perform(get("/api/imports/1").with(user())).andExpect(status().isForbidden());
        mvc.perform(get("/api/history/projects/1")).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/history/projects/1").with(user())).andExpect(status().isForbidden());
    }

    @Test
    void historyEndpoint_returnsRevisionsForAdmin() throws Exception {
        Integer id = projects.findAll().stream().filter(p -> p.getName().equals(projectName)).findFirst().orElseThrow().getId();
        mvc.perform(get("/api/history/projects/" + id).with(admin()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].type").value("ADD"))
                .andExpect(jsonPath("$[0].changedBy").value("system"))
                .andExpect(jsonPath("$[0].snapshot.name").value(projectName));
        mvc.perform(get("/api/history/unknown/" + id).with(admin())).andExpect(status().isBadRequest());
        mvc.perform(get("/api/history/projects/987654").with(admin())).andExpect(status().isNotFound());
    }
}
