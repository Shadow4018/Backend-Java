package com.java.tms.glossaryclient;

import io.github.resilience4j.circuitbreaker.CallNotPermittedException;
import io.github.resilience4j.circuitbreaker.annotation.CircuitBreaker;
import io.github.resilience4j.retry.annotation.Retry;
import org.springframework.beans.factory.BeanFactory;
import org.springframework.context.annotation.Primary;
import org.springframework.stereotype.Component;

/**
 * Lab 10: DECORATOR of the port {@link GlossaryLookup}. It implements the same interface and wraps the adapter
 * (REST or gRPC) chosen in Lab 9, so {@code GlossaryInsightService} neither knows nor changes: it injects the
 * port and gets this class ({@code @Primary}).
 *
 * <p>Order of the protection (Resilience4j's default aspect order): {@code Retry( CircuitBreaker( adapter ) )}.
 * Every attempt of the retry passes through the circuit breaker, so a dead glossary is first retried a few times,
 * then the breaker opens and the following calls fail at once, without waiting for a timeout.
 * All numbers live in application.yml ({@code resilience4j.*.instances.glossary}), none in the code.
 */
@Component
@Primary
public class ResilientGlossaryLookup implements GlossaryLookup {

    public static final String INSTANCE = "glossary";

    private final GlossaryLookup delegate;

    public ResilientGlossaryLookup(BeanFactory beanFactory) {
        // looked up BY NAME: the adapter bean is deliberately not an autowire candidate (see GlossaryClientBeans)
        this.delegate = beanFactory.getBean(GlossaryClientBeans.LOOKUP_ADAPTER, GlossaryLookup.class);
    }

    @Override
    @Retry(name = INSTANCE)
    @CircuitBreaker(name = INSTANCE, fallbackMethod = "circuitOpen")
    public GlossaryTermInfo findByTerm(String term) {
        return delegate.findByTerm(term);
    }

    /** Fallback: used ONLY when the breaker is open (any other exception passes through untouched). */
    public GlossaryTermInfo circuitOpen(String term, CallNotPermittedException ex) {
        throw new GlossaryCircuitOpenException("find term", ex);
    }
}
