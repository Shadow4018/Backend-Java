package com.java.tms.exception;

import com.java.tms.async.TaskOverloadedException;
import com.java.tms.common.dto.ApplicationErrorResponse;
import com.java.tms.glossaryclient.GlossaryCircuitOpenException;
import com.java.tms.glossaryclient.GlossaryTermNotFoundException;
import com.java.tms.glossaryclient.GlossaryUnavailableException;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.web.bind.MethodArgumentNotValidException;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;

/**
 * Pure unit tests for {@link GlobalExceptionHandler} — Lab 2 (Unit Testing).
 * No mocks are even needed for most cases (the class has no collaborators of its own);
 * {@link MethodArgumentNotValidException} requires a mocked constructor argument only
 * because its own constructor demands one, not because we're testing a dependency of
 * GlobalExceptionHandler.
 */
class GlobalExceptionHandlerTest {

    private final GlobalExceptionHandler handler = new GlobalExceptionHandler();

    @Test
    void handleIllegalArgument_anyMessage_returns400WithMessagePreserved() {
        // Arrange
        IllegalArgumentException ex = new IllegalArgumentException("Project not found: 42");

        // Act
        ResponseEntity<ApplicationErrorResponse> response = handler.handleIllegalArgument(ex);

        // Assert
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat(response.getBody()).isNotNull();
        assertThat(response.getBody().getMessage()).isEqualTo("Project not found: 42");
        assertThat(response.getBody().getError()).isEqualTo("IllegalArgumentException");
        assertThat(response.getBody().getStatus()).isEqualTo(400);
    }

    @Test
    void handleAccessDenied_anyMessage_returns403NotedAsForbiddenInBody() {
        // Arrange
        AccessDeniedException ex = new AccessDeniedException("Only the author may edit it");

        // Act
        ResponseEntity<ApplicationErrorResponse> response = handler.handleAccessDenied(ex);

        // Assert
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.FORBIDDEN);
        assertThat(response.getBody()).isNotNull();
        assertThat(response.getBody().getStatus()).isEqualTo(403);
        assertThat(response.getBody().getError()).isEqualTo("AccessDeniedException");
    }

    @Test
    void handleTaskOverloaded_savedExecutorRejection_returns503WithTryAgainMessage() {
        // Arrange: Lab 5 - a saturated executor must be a deliberate 503, never an
        // accidental, unmapped 500.
        TaskOverloadedException ex = new TaskOverloadedException(
                "The task queue is full right now - please try again in a moment", new RuntimeException("rejected"));

        // Act
        ResponseEntity<ApplicationErrorResponse> response = handler.handleTaskOverloaded(ex);

        // Assert
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.SERVICE_UNAVAILABLE);
        assertThat(response.getBody()).isNotNull();
        assertThat(response.getBody().getStatus()).isEqualTo(503);
        assertThat(response.getBody().getMessage()).contains("try again");
    }

    @Test
    void handleValidation_fieldErrorOnRequest_returns400() {
        // Arrange: MethodArgumentNotValidException requires a BindingResult-bearing
        // constructor argument it never asks us to inspect further here, so it's mocked
        // purely to satisfy the constructor, not as a collaborator under test.
        MethodArgumentNotValidException ex = mock(MethodArgumentNotValidException.class);
        org.mockito.Mockito.when(ex.getMessage()).thenReturn("name: must not be blank");

        // Act
        ResponseEntity<ApplicationErrorResponse> response = handler.handleValidation(ex);

        // Assert
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat(response.getBody()).isNotNull();
        assertThat(response.getBody().getMessage()).isEqualTo("name: must not be blank");
    }

    @Test
    void handleGlossaryTermNotFound_returns404() {
        // Lab 9: "not found" from the glossary, whichever transport reported it
        ResponseEntity<ApplicationErrorResponse> response =
                handler.handleGlossaryTermNotFound(new GlossaryTermNotFoundException("Sinner"));

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
        assertThat(response.getBody()).isNotNull();
        assertThat(response.getBody().getStatus()).isEqualTo(404);
        assertThat(response.getBody().getMessage()).contains("Sinner");
    }

    @Test
    void handleGlossaryUnavailable_returns503() {
        ResponseEntity<ApplicationErrorResponse> response = handler.handleGlossaryUnavailable(
                new GlossaryUnavailableException("Glossary service is unavailable (gRPC DEADLINE_EXCEEDED)"));

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.SERVICE_UNAVAILABLE);
        assertThat(response.getBody()).isNotNull();
        assertThat(response.getBody().getStatus()).isEqualTo(503);
        assertThat(response.getBody().getError()).isEqualTo("GlossaryUnavailableException");
    }

    @Test
    void handleGlossaryCircuitOpen_returns503_withTheReasonInTheMessage() {
        ResponseEntity<ApplicationErrorResponse> response = handler.handleGlossaryCircuitOpen(
                new GlossaryCircuitOpenException("find term", new RuntimeException("open")));

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.SERVICE_UNAVAILABLE);
        assertThat(response.getBody()).isNotNull();
        assertThat(response.getBody().getStatus()).isEqualTo(503);
        assertThat(response.getBody().getError()).isEqualTo("GlossaryCircuitOpenException");
        assertThat(response.getBody().getMessage()).contains("circuit breaker");
    }
}
