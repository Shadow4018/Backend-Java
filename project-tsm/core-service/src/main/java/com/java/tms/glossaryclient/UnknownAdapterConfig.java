package com.java.tms.glossaryclient;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Condition;
import org.springframework.context.annotation.ConditionContext;
import org.springframework.context.annotation.Conditional;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.type.AnnotatedTypeMetadata;

/**
 * Lab 9: active ONLY when {@code app.glossary-client.adapter} is missing or is neither {@code http} nor {@code grpc}.
 *
 * <p>Without it the application would still stop, but with the vague "no bean of type GlossaryLookup". The beans
 * below ask for the bound {@link GlossaryClientProperties}, so Spring Boot reports the REAL reason first:
 * "Failed to bind properties under 'app.glossary-client.adapter' ... Value: ftp ... Reason: failed to convert
 * to Adapter" (it also lists the allowed values HTTP, GRPC).
 */
@Configuration
@Conditional(UnknownAdapterConfig.UnknownAdapter.class)
public class UnknownAdapterConfig {

    @Bean(name = GlossaryClientBeans.LOOKUP_ADAPTER, autowireCandidate = false)
    public GlossaryLookup glossaryLookupAdapter(GlossaryClientProperties properties) {
        throw unsupported(properties);
    }

    @Bean(name = GlossaryClientBeans.CATALOG_ADAPTER, autowireCandidate = false)
    public GlossaryCatalog glossaryCatalogAdapter(GlossaryClientProperties properties) {
        throw unsupported(properties);
    }

    private static IllegalStateException unsupported(GlossaryClientProperties properties) {
        return new IllegalStateException(
                "app.glossary-client.adapter must be 'http' or 'grpc', but is: " + properties.getAdapter());
    }

    static class UnknownAdapter implements Condition {
        @Override
        public boolean matches(ConditionContext context, AnnotatedTypeMetadata metadata) {
            String value = context.getEnvironment().getProperty("app.glossary-client.adapter");
            return value == null
                    || !(value.trim().equalsIgnoreCase("http") || value.trim().equalsIgnoreCase("grpc"));
        }
    }
}
