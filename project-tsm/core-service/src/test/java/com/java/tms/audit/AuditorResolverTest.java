package com.java.tms.audit;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.AuthorityUtils;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;

import java.time.Instant;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/** Lab 11, tasks 2-3: who is "the current user" and what happens when there is none. */
class AuditorResolverTest {

    @AfterEach
    void clear() {
        SecurityContextHolder.clearContext();
    }

    private static Jwt jwt(String subject, String preferredUsername) {
        Jwt.Builder builder = Jwt.withTokenValue("t").header("alg", "none").subject(subject)
                .issuedAt(Instant.now()).expiresAt(Instant.now().plusSeconds(60));
        if (preferredUsername != null) {
            builder.claim("preferred_username", preferredUsername);
        }
        return builder.build();
    }

    @Test
    void noAuthentication_isSystem() {
        SecurityContextHolder.clearContext();
        assertThat(AuditorResolver.currentAuditor()).isEqualTo("system");
    }

    @Test
    void anonymous_isSystem() {
        SecurityContextHolder.getContext().setAuthentication(
                new AnonymousAuthenticationToken("k", "anonymousUser", AuthorityUtils.createAuthorityList("ROLE_ANONYMOUS")));
        assertThat(AuditorResolver.currentAuditor()).isEqualTo("system");
    }

    @Test
    void jwtWithPreferredUsername_usesIt() {
        Jwt jwt = jwt("sub-123", "alice");
        SecurityContextHolder.getContext().setAuthentication(new JwtAuthenticationToken(jwt, List.of()));
        assertThat(AuditorResolver.currentAuditor()).isEqualTo("alice");
    }

    @Test
    void jwtWithoutPreferredUsername_usesSubject() {
        Jwt jwt = jwt("sub-123", null);
        SecurityContextHolder.getContext().setAuthentication(new JwtAuthenticationToken(jwt, List.of()));
        assertThat(AuditorResolver.currentAuditor()).isEqualTo("sub-123");
    }

    @Test
    void plainAuthentication_usesName() {
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken("import-job", null, List.of()));
        assertThat(AuditorResolver.currentAuditor()).isEqualTo("import-job");
    }
}
