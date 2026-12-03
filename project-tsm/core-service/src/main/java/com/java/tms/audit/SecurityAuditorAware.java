package com.java.tms.audit;

import org.springframework.data.domain.AuditorAware;
import org.springframework.stereotype.Component;

import java.util.Optional;

/**
 * Lab 11, task 1-3: tells Spring Data auditing who to write into {@code createdBy} / {@code updatedBy}.
 * Always returns a value (see {@link AuditorResolver}): the logged-in user, or {@code "system"} when there is none.
 */
@Component("auditorAware")
public class SecurityAuditorAware implements AuditorAware<String> {

    @Override
    public Optional<String> getCurrentAuditor() {
        return Optional.of(AuditorResolver.currentAuditor());
    }
}
