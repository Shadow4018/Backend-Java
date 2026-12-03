package com.java.tms.audit;

import com.java.tms.domain.model.Project;
import com.java.tms.history.AuditHistoryService;
import com.java.tms.history.RevisionResponse;
import com.java.tms.repository.ProjectRepository;
import com.java.tms.repository.TextKeyRepository;
import com.java.tms.repository.TranslationRepository;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Lab 11, tasks 1-5 against the real wiring (Spring Data auditing + Envers + Liquibase schema on H2).
 *
 * <p>NOT {@code @Transactional}: Envers writes a revision when the transaction COMMITS, so the changes
 * must really be committed. The data is removed in {@link #cleanUp()}.
 */
@SpringBootTest
@ActiveProfiles("test")
class AuditingIntegrationTest {

    @Autowired
    ProjectRepository projects;
    @Autowired
    TextKeyRepository textKeys;
    @Autowired
    TranslationRepository translations;
    @Autowired
    AuditHistoryService history;
    @Autowired
    PlatformTransactionManager transactionManager;

    TransactionTemplate tx;

    @BeforeEach
    void setUp() {
        tx = new TransactionTemplate(transactionManager);
    }

    @AfterEach
    void cleanUp() {
        SecurityContextHolder.clearContext();
        translations.deleteAll();
        textKeys.deleteAll();
        projects.deleteAll();
    }

    private static void loginAs(String username) {
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(username, null, List.of()));
    }

    private Integer createProject() {
        Project project = new Project();
        project.setName("Audit " + UUID.randomUUID());
        project.setSourceLanguage("en");
        project.setTargetLanguage("uk");
        return tx.execute(status -> projects.save(project).getId());
    }

    @Test
    void auditFields_comeFromSecurityContext() {
        loginAs("alice");
        Integer id = createProject();

        loginAs("bob");
        tx.executeWithoutResult(status -> projects.findById(id).orElseThrow().setDescription("changed"));

        Project saved = projects.findById(id).orElseThrow();
        assertThat(saved.getCreatedBy()).isEqualTo("alice");
        assertThat(saved.getUpdatedBy()).isEqualTo("bob");
        assertThat(saved.getCreatedAt()).isNotNull();
        assertThat(saved.getUpdatedAt()).isNotNull();
    }

    @Test
    void noUser_fallsBackToSystem() {
        SecurityContextHolder.clearContext();
        Integer id = createProject();

        Project saved = projects.findById(id).orElseThrow();
        assertThat(saved.getCreatedBy()).isEqualTo("system");
        assertThat(saved.getUpdatedBy()).isEqualTo("system");
    }

    @Test
    void history_hasEveryVersionWithItsAuthor() {
        loginAs("alice");
        Integer id = createProject();
        loginAs("bob");
        tx.executeWithoutResult(status -> projects.findById(id).orElseThrow().setDescription("second version"));
        loginAs("carol");
        tx.executeWithoutResult(status -> projects.deleteById(id));

        List<RevisionResponse> revisions = history.history("projects", id);

        assertThat(revisions).extracting(RevisionResponse::type).containsExactly("ADD", "MOD", "DEL");
        assertThat(revisions).extracting(RevisionResponse::changedBy).containsExactly("alice", "bob", "carol");
        assertThat(revisions.get(1).snapshot()).containsEntry("description", "second version");
        assertThat(revisions.get(1).snapshot()).doesNotContainKey("updatedAt"); // @NotAudited
        assertThat(revisions.get(2).snapshot()).isNull();
        assertThat(revisions).extracting(RevisionResponse::revision).isSorted();
    }
}
