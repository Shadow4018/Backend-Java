package com.java.tms.glossaryclient;

import io.github.resilience4j.circuitbreaker.CircuitBreaker;
import io.github.resilience4j.core.registry.EntryAddedEvent;
import io.github.resilience4j.core.registry.EntryRemovedEvent;
import io.github.resilience4j.core.registry.EntryReplacedEvent;
import io.github.resilience4j.core.registry.RegistryEventConsumer;
import io.github.resilience4j.retry.Retry;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Lab 10: makes the protection VISIBLE in the log. Resilience4j publishes an event for every retry attempt and for
 * every state change of the breaker; the two registry consumers below subscribe to them as soon as an instance
 * ({@code glossary}) is created - Spring Boot's auto-configuration picks these beans up by their type.
 */
@Slf4j
@Configuration
public class ResilienceEventLogging {

    @Bean
    public RegistryEventConsumer<Retry> glossaryRetryLogger() {
        return new RegistryEventConsumer<>() {
            @Override
            public void onEntryAddedEvent(EntryAddedEvent<Retry> event) {
                Retry retry = event.getAddedEntry();
                retry.getEventPublisher()
                        .onRetry(e -> log.warn("[retry:{}] attempt {} of {} failed ({}), next attempt in {} ms",
                                e.getName(), e.getNumberOfRetryAttempts(), retry.getRetryConfig().getMaxAttempts(),
                                reason(e.getLastThrowable()), e.getWaitInterval().toMillis()))
                        .onSuccess(e -> log.info("[retry:{}] the call succeeded after {} retr{}",
                                e.getName(), e.getNumberOfRetryAttempts(),
                                e.getNumberOfRetryAttempts() == 1 ? "y" : "ies"))
                        .onError(e -> log.error("[retry:{}] giving up after {} attempts: {}",
                                e.getName(), e.getNumberOfRetryAttempts() + 1, reason(e.getLastThrowable())));
            }

            @Override
            public void onEntryRemovedEvent(EntryRemovedEvent<Retry> event) {
                // nothing to clean up
            }

            @Override
            public void onEntryReplacedEvent(EntryReplacedEvent<Retry> event) {
                // nothing to clean up
            }
        };
    }

    @Bean
    public RegistryEventConsumer<CircuitBreaker> glossaryCircuitBreakerLogger() {
        return new RegistryEventConsumer<>() {
            @Override
            public void onEntryAddedEvent(EntryAddedEvent<CircuitBreaker> event) {
                CircuitBreaker breaker = event.getAddedEntry();
                breaker.getEventPublisher()
                        .onStateTransition(e -> log.warn("[circuit-breaker:{}] {} -> {} (failure rate {}%)",
                                e.getCircuitBreakerName(), e.getStateTransition().getFromState(),
                                e.getStateTransition().getToState(),
                                breaker.getMetrics().getFailureRate()))
                        .onCallNotPermitted(e -> log.warn("[circuit-breaker:{}] OPEN - the call was not attempted",
                                e.getCircuitBreakerName()))
                        .onError(e -> log.debug("[circuit-breaker:{}] failed call recorded: {}",
                                e.getCircuitBreakerName(), reason(e.getThrowable())));
            }

            @Override
            public void onEntryRemovedEvent(EntryRemovedEvent<CircuitBreaker> event) {
                // nothing to clean up
            }

            @Override
            public void onEntryReplacedEvent(EntryReplacedEvent<CircuitBreaker> event) {
                // nothing to clean up
            }
        };
    }

    private static String reason(Throwable throwable) {
        return throwable == null ? "unknown" : throwable.getClass().getSimpleName() + ": " + throwable.getMessage();
    }
}
