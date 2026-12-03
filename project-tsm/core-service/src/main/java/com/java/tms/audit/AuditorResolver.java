package com.java.tms.audit;

import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.jwt.Jwt;

/**
 * Lab 11, tasks 2-3: the ONE place that decides "who is the current actor".
 * It is used both by Spring Data auditing ({@link SecurityAuditorAware}: createdBy / updatedBy)
 * and by Envers ({@link AuditRevisionListener}: the author of a revision), so the two can never disagree.
 *
 * <p>The user is taken from the {@code SecurityContext}: the {@code preferred_username} claim of the JWT,
 * otherwise {@link Authentication#getName()} (the JWT {@code sub}).
 *
 * <p>When there is NO user (a scheduled job, an event consumer, a startup task - any thread without an
 * authenticated {@code SecurityContext}) the audit columns are not left empty and no exception is thrown:
 * the actor is {@link #SYSTEM}. An empty author would make "who did it?" unanswerable, and a failing
 * auditor would break a legitimate background write.
 */
public final class AuditorResolver {

    /** The actor for changes made when nobody is logged in. */
    public static final String SYSTEM = "system";

    private AuditorResolver() {
    }

    public static String currentAuditor() {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication == null
                || !authentication.isAuthenticated()
                || authentication instanceof AnonymousAuthenticationToken) {
            return SYSTEM;
        }
        if (authentication.getPrincipal() instanceof Jwt jwt) {
            String preferredUsername = jwt.getClaimAsString("preferred_username");
            if (preferredUsername != null && !preferredUsername.isBlank()) {
                return preferredUsername;
            }
        }
        String name = authentication.getName();
        return (name == null || name.isBlank()) ? SYSTEM : name;
    }
}
