package com.java.tms.idempotency;

import com.java.tms.repository.ProjectRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.Duration;
import java.time.Instant;
import java.util.HexFormat;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Lab 10, task 2: the Idempotency-Key header on POST /api/projects, end to end (real filter, real database table,
 * real controller). Every test is rolled back, so projects and stored keys never leak into other tests.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class IdempotencyKeyTest {

    @Autowired
    private org.springframework.test.web.servlet.MockMvc mockMvc;
    @Autowired
    private ProjectRepository projectRepository;
    @Autowired
    private IdempotencyStore store;

    private static String body(String name) {
        return "{\"name\":\"" + name + "\",\"sourceLanguage\":\"en\",\"targetLanguage\":\"uk\"}";
    }

    private ResultActions create(String name, String user, String key) throws Exception {
        return createWithBody(body(name), user, key);
    }

    private ResultActions createWithBody(String json, String user, String key) throws Exception {
        MockHttpServletRequestBuilder request = post("/api/projects")
                .with(jwt().jwt(token -> token.subject(user)).authorities(new SimpleGrantedAuthority("ROLE_ADMIN")))
                .contentType("application/json")
                .content(json);
        if (key != null) {
            request.header("Idempotency-Key", key);
        }
        return mockMvc.perform(request);
    }

    /** the same fingerprint the filter computes: SHA-256 of "POST /api/projects\n" + body */
    private static String fingerprint(String json) throws Exception {
        MessageDigest digest = MessageDigest.getInstance("SHA-256");
        digest.update("POST /api/projects\n".getBytes(StandardCharsets.UTF_8));
        digest.update(json.getBytes(StandardCharsets.UTF_8));
        return HexFormat.of().formatHex(digest.digest());
    }

    @Test
    void requestsWithoutTheHeader_workAsUsual_everyOneCreatesAProject() throws Exception {
        long before = projectRepository.count();

        create("Plain One", "alice", null).andExpect(status().isCreated());
        create("Plain Two", "alice", null).andExpect(status().isCreated());

        assertThat(projectRepository.count()).isEqualTo(before + 2);
    }

    @Test
    void secondRequestWithTheSameKey_getsTheStoredResponse_andCreatesNothing() throws Exception {
        long before = projectRepository.count();

        String first = create("Idem Project", "alice", "key-1")
                .andExpect(status().isCreated())
                .andExpect(header().doesNotExist("Idempotent-Replayed"))
                .andReturn().getResponse().getContentAsString();
        assertThat(projectRepository.count()).isEqualTo(before + 1);

        String second = create("Idem Project", "alice", "key-1")
                .andExpect(status().isCreated())              // the SAME status as the first answer
                .andExpect(header().string("Idempotent-Replayed", "true"))
                .andReturn().getResponse().getContentAsString();

        assertThat(second).isEqualTo(first);                      // the SAME body (same id)
        assertThat(projectRepository.count()).isEqualTo(before + 1); // no second project
    }

    @Test
    void theKeyBelongsToTheUser_theSameKeyFromAnotherUserIsAnotherRequest() throws Exception {
        long before = projectRepository.count();

        create("Alice Project", "alice", "shared-key").andExpect(status().isCreated());
        create("Bob Project", "bob", "shared-key")
                .andExpect(status().isCreated())
                .andExpect(header().doesNotExist("Idempotent-Replayed"))
                .andExpect(jsonPath("$.name").value("Bob Project"));

        assertThat(projectRepository.count()).isEqualTo(before + 2);
    }

    @Test
    void aClientErrorIsStoredAndReplayed_onlyServerErrorsAreNot() throws Exception {
        String invalid = "{\"name\":\"\",\"sourceLanguage\":\"en\",\"targetLanguage\":\"uk\"}";

        String first = createWithBody(invalid, "alice", "bad-1").andExpect(status().isBadRequest())
                .andReturn().getResponse().getContentAsString();
        String second = createWithBody(invalid, "alice", "bad-1").andExpect(status().isBadRequest())
                .andExpect(header().string("Idempotent-Replayed", "true"))
                .andReturn().getResponse().getContentAsString();

        assertThat(second).isEqualTo(first);
    }

    @Test
    void theSameKeyWithAnotherRequest_isRejectedWith422() throws Exception {
        long before = projectRepository.count();
        create("First Body", "alice", "key-422").andExpect(status().isCreated());

        create("Other Body", "alice", "key-422")
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.status").value(422));

        assertThat(projectRepository.count()).isEqualTo(before + 1);
    }

    @Test
    void theSameKeyWhileTheFirstRequestIsStillRunning_isAConflict() throws Exception {
        // simulate "request 1 has claimed the key and is still working": an IN_PROGRESS row with the same fingerprint
        store.tryClaim("alice", "key-409", fingerprint(body("Slow One")), Instant.now());

        create("Slow One", "alice", "key-409")
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.status").value(409));
    }

    @Test
    void anExpiredKey_isNotReplayed_theRequestIsProcessedAgain() throws Exception {
        store.tryClaim("alice", "key-old", "whatever", Instant.now().minus(Duration.ofDays(2))); // ttl is 24h
        store.complete("alice", "key-old", 201, "application/json", "{\"id\":999,\"name\":\"Old Answer\"}");

        create("Fresh Project", "alice", "key-old")
                .andExpect(status().isCreated())
                .andExpect(header().doesNotExist("Idempotent-Replayed"))
                .andExpect(jsonPath("$.name").value("Fresh Project"));
    }

    @Test
    void aBlankOrTooLongKey_isABadRequest() throws Exception {
        create("Blank Key", "alice", "   ").andExpect(status().isBadRequest());
        create("Long Key", "alice", "k".repeat(IdempotencyFilter.MAX_KEY_LENGTH + 1)).andExpect(status().isBadRequest());
    }

    @Test
    void withoutAToken_securityAnswersFirst_andNothingIsStored() throws Exception {
        mockMvc.perform(post("/api/projects")
                        .header("Idempotency-Key", "anon-key")
                        .contentType("application/json")
                        .content(body("Anonymous")))
                .andExpect(status().isUnauthorized());

        assertThat(store.find("anonymousUser", "anon-key")).isEmpty();
    }
}
