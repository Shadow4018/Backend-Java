package com.java.tms.glossaryclient;

import io.github.resilience4j.circuitbreaker.CallNotPermittedException;
import io.github.resilience4j.circuitbreaker.annotation.CircuitBreaker;
import io.github.resilience4j.retry.annotation.Retry;
import org.springframework.beans.factory.BeanFactory;
import org.springframework.context.annotation.Primary;
import org.springframework.stereotype.Component;

import java.util.List;

/**
 * Lab 10: DECORATOR of the port {@link GlossaryCatalog} - same idea as {@link ResilientGlossaryLookup}. It uses the
 * SAME configuration instance ({@code glossary}): both ports talk to one remote service, so the breaker must
 * judge that service as a whole, not each port separately.
 */
@Component
@Primary
public class ResilientGlossaryCatalog implements GlossaryCatalog {

    private final GlossaryCatalog delegate;

    public ResilientGlossaryCatalog(BeanFactory beanFactory) {
        // looked up BY NAME: the adapter bean is deliberately not an autowire candidate (see GlossaryClientBeans)
        this.delegate = beanFactory.getBean(GlossaryClientBeans.CATALOG_ADAPTER, GlossaryCatalog.class);
    }

    @Override
    @Retry(name = ResilientGlossaryLookup.INSTANCE)
    @CircuitBreaker(name = ResilientGlossaryLookup.INSTANCE, fallbackMethod = "circuitOpen")
    public List<GlossaryTermInfo> listAll() {
        return delegate.listAll();
    }

    public List<GlossaryTermInfo> circuitOpen(CallNotPermittedException ex) {
        throw new GlossaryCircuitOpenException("list terms", ex);
    }
}
