package com.java.tms.glossaryclient;

import io.github.resilience4j.circuitbreaker.CircuitBreaker;
import io.github.resilience4j.circuitbreaker.CircuitBreakerRegistry;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.reset;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Lab 10: the REAL production wiring (Spring AOP + the numbers from application.yml) around a FAKE adapter. The
 * adapters are replaced by name, so the decorators ({@code @Primary}, the beans the application injects) are the real
 * ones. Checks: retry only for temporary failures, the circuit breaker opens / half-opens / closes, the fallback
 * throws its own exception.
 */
@SpringBootTest(properties = {
        // keep the tests fast: the production value (300 ms) is only a pause between attempts
        "resilience4j.retry.instances.glossary.wait-duration=10ms"
})
@ActiveProfiles("test")
class ResilientGlossaryTest {

    private static final GlossaryTermInfo SINNER = new GlossaryTermInfo(1, "Sinner", "Грішник", "d");

    @MockitoBean(name = GlossaryClientBeans.LOOKUP_ADAPTER)
    private GlossaryLookup lookupAdapter;
    @MockitoBean(name = GlossaryClientBeans.CATALOG_ADAPTER)
    private GlossaryCatalog catalogAdapter;

    @Autowired
    private GlossaryLookup lookup; // = the @Primary decorator
    @Autowired
    private GlossaryCatalog catalog;
    @Autowired
    private CircuitBreakerRegistry breakers;

    private CircuitBreaker breaker() {
        return breakers.circuitBreaker(ResilientGlossaryLookup.INSTANCE);
    }

    @BeforeEach
    void freshBreaker() {
        breaker().reset(); // CLOSED, empty window - tests must not influence each other
        reset(lookupAdapter, catalogAdapter);
    }

    @Test
    void theApplicationInjectsTheDecorators_notTheAdapters() {
        assertThat(lookup).isInstanceOf(ResilientGlossaryLookup.class);
        assertThat(catalog).isInstanceOf(ResilientGlossaryCatalog.class);
    }

    @Test
    void temporaryFailure_isRetried_andTheLastAttemptSucceeds() {
        when(lookupAdapter.findByTerm("Sinner"))
                .thenThrow(new GlossaryTransientException("refused"))
                .thenThrow(new GlossaryTransientException("timeout"))
                .thenReturn(SINNER);

        assertThat(lookup.findByTerm("Sinner")).isEqualTo(SINNER);

        verify(lookupAdapter, times(3)).findByTerm("Sinner"); // max-attempts: 3
    }

    @Test
    void temporaryFailure_thatNeverGoesAway_stopsAfterMaxAttempts() {
        when(lookupAdapter.findByTerm("Sinner")).thenThrow(new GlossaryTransientException("refused"));

        assertThatThrownBy(() -> lookup.findByTerm("Sinner")).isInstanceOf(GlossaryTransientException.class);

        verify(lookupAdapter, times(3)).findByTerm("Sinner");
    }

    @Test
    void termNotFound_isNotRetried() {
        when(lookupAdapter.findByTerm("Nope")).thenThrow(new GlossaryTermNotFoundException("Nope"));

        assertThatThrownBy(() -> lookup.findByTerm("Nope")).isInstanceOf(GlossaryTermNotFoundException.class);

        verify(lookupAdapter, times(1)).findByTerm("Nope");
    }

    @Test
    void finalFailure_isNotRetried_repeatingItWouldGiveTheSameAnswer() {
        // e.g. HTTP 400/401 or gRPC INVALID_ARGUMENT: unavailable, but NOT temporary
        when(lookupAdapter.findByTerm("Sinner")).thenThrow(new GlossaryUnavailableException("401"));

        assertThatThrownBy(() -> lookup.findByTerm("Sinner")).isInstanceOf(GlossaryUnavailableException.class);

        verify(lookupAdapter, times(1)).findByTerm("Sinner");
    }

    @Test
    void notFoundDoesNotCountAsFailure_theBreakerStaysClosed() {
        when(lookupAdapter.findByTerm("Nope")).thenThrow(new GlossaryTermNotFoundException("Nope"));

        for (int i = 0; i < 10; i++) {
            assertThatThrownBy(() -> lookup.findByTerm("Nope")).isInstanceOf(GlossaryTermNotFoundException.class);
        }

        assertThat(breaker().getState()).isEqualTo(CircuitBreaker.State.CLOSED);
    }

    @Test
    void breakerOpens_thenFailsFast_withTheFallbacksOwnException() {
        when(lookupAdapter.findByTerm("Sinner")).thenThrow(new GlossaryTransientException("refused"));

        // 1st request: 3 failed attempts (3 calls < minimum-number-of-calls: 4, so the breaker is still CLOSED)
        assertThatThrownBy(() -> lookup.findByTerm("Sinner")).isInstanceOf(GlossaryTransientException.class);
        assertThat(breaker().getState()).isEqualTo(CircuitBreaker.State.CLOSED);

        // 2nd request: the 4th failed call reaches the minimum, 100% >= 50% -> OPEN; the retry then meets the open breaker
        assertThatThrownBy(() -> lookup.findByTerm("Sinner")).isInstanceOf(GlossaryCircuitOpenException.class);
        assertThat(breaker().getState()).isEqualTo(CircuitBreaker.State.OPEN);
        verify(lookupAdapter, times(4)).findByTerm("Sinner");

        // 3rd request: fail fast - the adapter is NOT called any more
        assertThatThrownBy(() -> lookup.findByTerm("Sinner"))
                .isInstanceOf(GlossaryCircuitOpenException.class)
                .isInstanceOf(GlossaryUnavailableException.class); // still mapped to 503 by the existing handler
        verify(lookupAdapter, times(4)).findByTerm("Sinner");
    }

    @Test
    void halfOpen_successfulProbesCloseTheBreaker() {
        when(lookupAdapter.findByTerm("Sinner")).thenThrow(new GlossaryTransientException("refused"));
        openTheBreaker();

        breaker().transitionToHalfOpenState(); // what the wait-duration-in-open-state timer does
        reset(lookupAdapter);
        when(lookupAdapter.findByTerm("Sinner")).thenReturn(SINNER);

        // permitted-number-of-calls-in-half-open-state: 2 successful probes
        assertThat(lookup.findByTerm("Sinner")).isEqualTo(SINNER);
        assertThat(lookup.findByTerm("Sinner")).isEqualTo(SINNER);

        assertThat(breaker().getState()).isEqualTo(CircuitBreaker.State.CLOSED);
    }

    @Test
    void halfOpen_failedProbesOpenTheBreakerAgain() {
        when(lookupAdapter.findByTerm("Sinner")).thenThrow(new GlossaryTransientException("refused"));
        openTheBreaker();

        breaker().transitionToHalfOpenState();

        assertThatThrownBy(() -> lookup.findByTerm("Sinner")).isInstanceOf(GlossaryUnavailableException.class);
        assertThatThrownBy(() -> lookup.findByTerm("Sinner")).isInstanceOf(GlossaryUnavailableException.class);

        assertThat(breaker().getState()).isEqualTo(CircuitBreaker.State.OPEN);
    }

    @Test
    void theCatalogPortIsProtectedToo_andSharesTheBreakerWithTheLookupPort() {
        when(lookupAdapter.findByTerm("Sinner")).thenThrow(new GlossaryTransientException("refused"));
        openTheBreaker();

        // the breaker opened by LOOKUP failures also protects LIST calls: it judges the remote service as a whole
        assertThatThrownBy(() -> catalog.listAll()).isInstanceOf(GlossaryCircuitOpenException.class);
        verify(catalogAdapter, times(0)).listAll();
    }

    @Test
    void catalogTemporaryFailure_isRetried() {
        when(catalogAdapter.listAll())
                .thenThrow(new GlossaryTransientException("timeout"))
                .thenReturn(List.of(SINNER));

        assertThat(catalog.listAll()).containsExactly(SINNER);

        verify(catalogAdapter, times(2)).listAll();
    }

    private void openTheBreaker() {
        assertThatThrownBy(() -> lookup.findByTerm("Sinner")).isInstanceOf(GlossaryUnavailableException.class);
        assertThatThrownBy(() -> lookup.findByTerm("Sinner")).isInstanceOf(GlossaryUnavailableException.class);
        assertThat(breaker().getState()).isEqualTo(CircuitBreaker.State.OPEN);
    }
}
