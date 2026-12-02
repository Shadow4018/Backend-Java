package com.java.tms.idempotency;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.java.tms.common.dto.ApplicationErrorResponse;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ReadListener;
import jakarta.servlet.ServletException;
import jakarta.servlet.ServletInputStream;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletRequestWrapper;
import jakarta.servlet.http.HttpServletResponse;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DataAccessException;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;
import org.springframework.util.AntPathMatcher;
import org.springframework.web.filter.OncePerRequestFilter;
import org.springframework.web.util.ContentCachingResponseWrapper;

import java.io.BufferedReader;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Instant;
import java.util.HexFormat;
import java.util.Optional;

/**
 * Lab 10, task 2: the {@code Idempotency-Key} header on a POST that CREATES something
 * ({@code POST /api/projects}; the paths are listed in {@code app.idempotency.path-patterns}).
 *
 * <ul>
 *   <li>No header -> the request is processed as usual.</li>
 *   <li>First request with a key -> the key is claimed, the request is processed, the response (status, type, body)
 *       is stored.</li>
 *   <li>Repeated request with the same key (from the SAME user) -> the STORED response is sent back with the header
 *       {@code Idempotent-Replayed: true}; the controller is NOT called, so nothing is created twice.</li>
 *   <li>The key belongs to the user: the same key from another user is a different request.</li>
 *   <li>A 5xx response (or an exception) is NOT stored - the key is released so the client may simply retry.</li>
 *   <li>Same key, but a different request (other body/path) -> 422; the same key while the first request is still
 *       running -> 409.</li>
 * </ul>
 *
 * <p>It is a servlet filter, so it sees the FINAL response (including errors produced by the exception handler).
 * It runs after the Spring Security filter chain (default order = last), hence the authenticated user is known.
 */
@Slf4j
@Component
public class IdempotencyFilter extends OncePerRequestFilter {

    public static final String HEADER = "Idempotency-Key";
    public static final String REPLAYED_HEADER = "Idempotent-Replayed";
    static final int MAX_KEY_LENGTH = 128;

    private final IdempotencyProperties properties;
    private final IdempotencyStore store;
    private final ObjectMapper objectMapper;
    private final AntPathMatcher pathMatcher = new AntPathMatcher();

    public IdempotencyFilter(IdempotencyProperties properties, IdempotencyStore store, ObjectMapper objectMapper) {
        this.properties = properties;
        this.store = store;
        this.objectMapper = objectMapper;
    }

    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        if (!HttpMethod.POST.matches(request.getMethod())) {
            return true;
        }
        String path = request.getRequestURI();
        return properties.getPathPatterns().stream().noneMatch(pattern -> pathMatcher.match(pattern, path));
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        String key = request.getHeader(HEADER);
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (key == null || authentication == null || !authentication.isAuthenticated()
                || authentication instanceof AnonymousAuthenticationToken) {
            chain.doFilter(request, response); // no header (or nobody to bind the key to): the usual mode
            return;
        }
        if (key.isBlank() || key.length() > MAX_KEY_LENGTH) {
            writeError(response, HttpStatus.BAD_REQUEST, new IllegalArgumentException(
                    HEADER + " must be 1-" + MAX_KEY_LENGTH + " characters long"));
            return;
        }

        String username = authentication.getName();
        byte[] body = request.getInputStream().readAllBytes();
        String requestHash = fingerprint(request, body);
        Instant now = Instant.now();

        store.deleteIfExpired(username, key, now.minus(properties.getTtl())); // an old answer is not replayed
        if (!store.tryClaim(username, key, requestHash, now)) {
            answerForExistingKey(username, key, requestHash, response);
            return;
        }

        ContentCachingResponseWrapper cachedResponse = new ContentCachingResponseWrapper(response);
        boolean finished = false;
        try {
            chain.doFilter(new CachedBodyRequest(request, body), cachedResponse);
            finished = true;
        } finally {
            if (!finished) {
                store.release(username, key); // an exception: nothing is remembered
            }
        }
        remember(username, key, cachedResponse);
        cachedResponse.copyBodyToResponse(); // the wrapper holds the body back until this call
    }

    private void remember(String username, String key, ContentCachingResponseWrapper response) {
        try {
            if (response.getStatus() >= 500) {
                store.release(username, key); // 5xx is NOT stored: the client may retry with the same key
                log.info("Idempotency-Key {} released: the response was {}", key, response.getStatus());
            } else {
                store.complete(username, key, response.getStatus(), response.getContentType(),
                        new String(response.getContentAsByteArray(), StandardCharsets.UTF_8));
            }
        } catch (DataAccessException ex) {
            // the client still gets the real response; do not leave a key stuck in IN_PROGRESS
            log.error("Could not store the response for Idempotency-Key {}", key, ex);
            try {
                store.release(username, key);
            } catch (DataAccessException ignored) {
                // nothing more can be done
            }
        }
    }

    private void answerForExistingKey(String username, String key, String requestHash, HttpServletResponse response)
            throws IOException {
        Optional<IdempotencyRecord> existing = store.find(username, key);
        if (existing.isEmpty()) { // released a moment ago
            writeError(response, HttpStatus.CONFLICT,
                    new IdempotencyConflictException("The request with this Idempotency-Key just finished; retry"));
            return;
        }
        IdempotencyRecord record = existing.get();
        if (!record.requestHash().equals(requestHash)) {
            writeError(response, HttpStatus.UNPROCESSABLE_ENTITY, new IdempotencyKeyReusedException(
                    "This Idempotency-Key was already used with a different request"));
        } else if (!record.isCompleted()) {
            writeError(response, HttpStatus.CONFLICT, new IdempotencyConflictException(
                    "A request with this Idempotency-Key is still being processed"));
        } else {
            log.info("Idempotency-Key {} replayed: the stored response {} is returned", key, record.responseStatus());
            response.setStatus(record.responseStatus());
            if (record.responseContentType() != null) {
                response.setContentType(record.responseContentType());
            }
            response.setHeader(REPLAYED_HEADER, "true");
            if (record.responseBody() != null && !record.responseBody().isEmpty()) {
                response.getOutputStream().write(record.responseBody().getBytes(StandardCharsets.UTF_8));
            }
        }
    }

    private void writeError(HttpServletResponse response, HttpStatus status, Exception ex) throws IOException {
        response.setStatus(status.value());
        response.setContentType(MediaType.APPLICATION_JSON_VALUE);
        response.getOutputStream().write(objectMapper.writeValueAsBytes(new ApplicationErrorResponse(ex, status.value())));
    }

    /** SHA-256 of "METHOD path" + body: the same key must always mean the same request. */
    private static String fingerprint(HttpServletRequest request, byte[] body) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            digest.update((request.getMethod() + " " + request.getRequestURI() + "\n").getBytes(StandardCharsets.UTF_8));
            digest.update(body);
            return HexFormat.of().formatHex(digest.digest());
        } catch (NoSuchAlgorithmException ex) {
            throw new IllegalStateException("SHA-256 is always available", ex);
        }
    }

    /** The body was read once to compute the fingerprint; this wrapper lets the controller read it again. */
    private static final class CachedBodyRequest extends HttpServletRequestWrapper {

        private final byte[] body;

        CachedBodyRequest(HttpServletRequest request, byte[] body) {
            super(request);
            this.body = body;
        }

        @Override
        public ServletInputStream getInputStream() {
            ByteArrayInputStream source = new ByteArrayInputStream(body);
            return new ServletInputStream() {
                @Override
                public boolean isFinished() {
                    return source.available() == 0;
                }

                @Override
                public boolean isReady() {
                    return true;
                }

                @Override
                public void setReadListener(ReadListener listener) {
                    throw new UnsupportedOperationException("synchronous reading only");
                }

                @Override
                public int read() {
                    return source.read();
                }

                @Override
                public int read(byte[] buffer, int offset, int length) {
                    return source.read(buffer, offset, length);
                }
            };
        }

        @Override
        public BufferedReader getReader() {
            String encoding = getCharacterEncoding() != null ? getCharacterEncoding() : StandardCharsets.UTF_8.name();
            return new BufferedReader(new InputStreamReader(getInputStream(), java.nio.charset.Charset.forName(encoding)));
        }
    }
}
