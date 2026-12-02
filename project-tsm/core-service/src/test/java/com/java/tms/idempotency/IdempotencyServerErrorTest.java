package com.java.tms.idempotency;

import com.java.tms.async.TaskOverloadedException;
import com.java.tms.domain.dto.ProjectCreateRequest;
import com.java.tms.domain.dto.ProjectResponse;
import com.java.tms.service.ProjectService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.transaction.annotation.Transactional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Lab 10, task 2: a 5xx answer is NOT stored, so the client can repeat the request with the SAME key. The service is
 * replaced by a mock that fails once (-> 503) and then works (kept apart from IdempotencyKeyTest, which needs the real one).
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class IdempotencyServerErrorTest {

    private static final String BODY = "{\"name\":\"Retry Me\",\"sourceLanguage\":\"en\",\"targetLanguage\":\"uk\"}";

    @Autowired
    private MockMvc mockMvc;
    @Autowired
    private IdempotencyStore store;

    @MockitoBean
    private ProjectService projectService;

    private ResultActions createWithKey() throws Exception {
        return mockMvc.perform(post("/api/projects")
                .with(jwt().jwt(token -> token.subject("alice")).authorities(new SimpleGrantedAuthority("ROLE_ADMIN")))
                .header("Idempotency-Key", "retry-key")
                .contentType("application/json")
                .content(BODY));
    }

    @Test
    void aServerError_isNotRemembered_theSameKeyCanBeRetriedAndIsProcessedAgain() throws Exception {
        ProjectResponse created = new ProjectResponse(7, "Retry Me", null, "en", "uk", null);
        when(projectService.create(any(ProjectCreateRequest.class)))
                .thenThrow(new TaskOverloadedException("busy", null)) // -> 503
                .thenReturn(created);

        createWithKey().andExpect(status().isServiceUnavailable());
        assertThat(store.find("alice", "retry-key")).isEmpty(); // the key was released

        createWithKey()
                .andExpect(status().isCreated()) // processed again, NOT a replay of the 503
                .andExpect(header().doesNotExist("Idempotent-Replayed"));

        verify(projectService, times(2)).create(any(ProjectCreateRequest.class));
        assertThat(store.find("alice", "retry-key")).isPresent(); // the success IS remembered
    }
}
