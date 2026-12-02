package com.java.tms.idempotency;

import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import lombok.Getter;
import lombok.Setter;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

import java.time.Duration;
import java.util.List;

/**
 * Lab 10: settings of the {@code Idempotency-Key} support ({@code app.idempotency.*} in application.yml).
 * There are no defaults in the code: a missing value stops the application at startup.
 */
@Getter
@Setter
@Validated
@ConfigurationProperties(prefix = "app.idempotency")
public class IdempotencyProperties {

    /** Ant patterns of the POST paths that accept the header, e.g. {@code /api/projects}. */
    @NotEmpty
    private List<String> pathPatterns;

    /** How long a stored response is kept; afterwards the same key may be used again. */
    @NotNull
    private Duration ttl;
}
