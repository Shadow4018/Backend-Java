package com.java.tms.exception;

import com.java.tms.async.TaskOverloadedException;
import com.java.tms.glossaryclient.GlossaryCircuitOpenException;
import com.java.tms.glossaryclient.GlossaryTermNotFoundException;
import com.java.tms.glossaryclient.GlossaryUnavailableException;
import com.java.tms.common.dto.ApplicationErrorResponse;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

@Slf4j // lombok annotation to generate a logger for this class
@RestControllerAdvice // not just controller, but a global exception handler for all controllers
public class GlobalExceptionHandler {

    @ExceptionHandler(IllegalArgumentException.class)
    public ResponseEntity<ApplicationErrorResponse> handleIllegalArgument(IllegalArgumentException ex) {
        log.warn("IllegalArgumentException: {}", ex.getMessage());
        return new ResponseEntity<>(new ApplicationErrorResponse(ex, HttpStatus.BAD_REQUEST.value()), HttpStatus.BAD_REQUEST);
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<ApplicationErrorResponse> handleValidation(MethodArgumentNotValidException ex) {
        log.warn("Validation failed: {}", ex.getMessage());
        return new ResponseEntity<>(new ApplicationErrorResponse(ex, HttpStatus.BAD_REQUEST.value()), HttpStatus.BAD_REQUEST);
    }

    // AccessDeniedException from @PreAuthorize (AC7) is otherwise handled by Spring Security's
    // own entry point, but this makes the 403 body consistent with the rest of the API.
    @ExceptionHandler(AccessDeniedException.class)
    public ResponseEntity<ApplicationErrorResponse> handleAccessDenied(AccessDeniedException ex) {
        log.warn("Access denied: {}", ex.getMessage());
        return new ResponseEntity<>(new ApplicationErrorResponse(ex, HttpStatus.FORBIDDEN.value()), HttpStatus.FORBIDDEN);
    }

    // Lab 5: a saturated executor is a deliberate, explicit "try again later" (503), never
    // an accidental, unmapped 500.
    @ExceptionHandler(TaskOverloadedException.class)
    public ResponseEntity<ApplicationErrorResponse> handleTaskOverloaded(TaskOverloadedException ex) {
        log.warn("Task rejected by a saturated executor: {}", ex.getMessage());
        return new ResponseEntity<>(new ApplicationErrorResponse(ex, HttpStatus.SERVICE_UNAVAILABLE.value()), HttpStatus.SERVICE_UNAVAILABLE);
    }

    // Lab 9: the ONLY place that turns glossary-client failures into HTTP. Whatever transport the glossary
    // is reached by (REST or gRPC), the rest of the application sees just these two exceptions - never
    // RestClientException, FeignException or StatusRuntimeException.
    @ExceptionHandler(GlossaryTermNotFoundException.class)
    public ResponseEntity<ApplicationErrorResponse> handleGlossaryTermNotFound(GlossaryTermNotFoundException ex) {
        log.info("{}", ex.getMessage());
        return new ResponseEntity<>(new ApplicationErrorResponse(ex, HttpStatus.NOT_FOUND.value()), HttpStatus.NOT_FOUND);
    }

    @ExceptionHandler(GlossaryUnavailableException.class)
    public ResponseEntity<ApplicationErrorResponse> handleGlossaryUnavailable(GlossaryUnavailableException ex) {
        log.warn("Glossary service unavailable: {}", ex.getMessage());
        return new ResponseEntity<>(new ApplicationErrorResponse(ex, HttpStatus.SERVICE_UNAVAILABLE.value()), HttpStatus.SERVICE_UNAVAILABLE);
    }

    // Lab 11: 404 for a missing import execution / import file / entity history
    @ExceptionHandler(ResourceNotFoundException.class)
    public ResponseEntity<ApplicationErrorResponse> handleNotFound(ResourceNotFoundException ex) {
        log.info("{}", ex.getMessage());
        return new ResponseEntity<>(new ApplicationErrorResponse(ex, HttpStatus.NOT_FOUND.value()), HttpStatus.NOT_FOUND);
    }

    // Lab 11: 409 - e.g. the same CSV file was already imported
    @ExceptionHandler(ConflictException.class)
    public ResponseEntity<ApplicationErrorResponse> handleConflict(ConflictException ex) {
        log.warn("Conflict: {}", ex.getMessage());
        return new ResponseEntity<>(new ApplicationErrorResponse(ex, HttpStatus.CONFLICT.value()), HttpStatus.CONFLICT);
    }

    // Lab 12, task 5: the admin report would be too big -> a clear 422, not a hung request or an out-of-memory error
    @ExceptionHandler(com.java.tms.report.ReportTooLargeException.class)
    public ResponseEntity<ApplicationErrorResponse> handleReportTooLarge(com.java.tms.report.ReportTooLargeException ex) {
        log.warn("{}", ex.getMessage());
        return new ResponseEntity<>(new ApplicationErrorResponse(ex, HttpStatus.UNPROCESSABLE_ENTITY.value()), HttpStatus.UNPROCESSABLE_ENTITY);
    }

    // Lab 12, task 6: a template/renderer failure is an ERROR response (JSON, 500) - the client never gets a half-built PDF
    @ExceptionHandler(com.java.tms.report.ReportGenerationException.class)
    public ResponseEntity<ApplicationErrorResponse> handleReportGeneration(com.java.tms.report.ReportGenerationException ex) {
        log.error("Document generation failed", ex);
        return new ResponseEntity<>(new ApplicationErrorResponse(ex, HttpStatus.INTERNAL_SERVER_ERROR.value()), HttpStatus.INTERNAL_SERVER_ERROR);
    }

    // Lab 10: the circuit breaker around the glossary is open. The fallback turned the "rejected" state into this OWN
    // exception; here it becomes 503 with a message that explains the reason (the call never reached the glossary).
    // More specific than the handler above, so Spring picks this one for it.
    @ExceptionHandler(GlossaryCircuitOpenException.class)
    public ResponseEntity<ApplicationErrorResponse> handleGlossaryCircuitOpen(GlossaryCircuitOpenException ex) {
        log.warn("Glossary call rejected, circuit breaker is open: {}", ex.getMessage());
        return new ResponseEntity<>(new ApplicationErrorResponse(ex, HttpStatus.SERVICE_UNAVAILABLE.value()), HttpStatus.SERVICE_UNAVAILABLE);
    }
}
