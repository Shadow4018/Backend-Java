package com.java.tms.audit;

import org.springframework.context.annotation.Configuration;
import org.springframework.data.jpa.repository.config.EnableJpaAuditing;

/**
 * Lab 11, task 1: switches on Spring Data JPA auditing ({@code @CreatedDate}, {@code @CreatedBy}, ...).
 * It lives in its own class (not on {@code TmsApplication}) so that slice tests such as {@code @WebMvcTest}
 * do not need a JPA metamodel.
 */
@Configuration
@EnableJpaAuditing(auditorAwareRef = "auditorAware", dateTimeProviderRef = "auditDateTimeProvider")
public class AuditingConfig {

    /** One clock for auditing: {@code LocalDateTime} (maps to DATETIME(6)), no time-zone surprises with MariaDB. */
    @org.springframework.context.annotation.Bean("auditDateTimeProvider")
    public org.springframework.data.auditing.DateTimeProvider auditDateTimeProvider() {
        return () -> java.util.Optional.of(java.time.LocalDateTime.now());
    }
}
