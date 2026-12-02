package com.java.tms.glossaryclient.grpc;

import com.java.tms.glossaryclient.GlossaryCatalog;
import com.java.tms.glossaryclient.GlossaryClientBeans;
import com.java.tms.glossaryclient.GlossaryClientProperties;
import com.java.tms.glossaryclient.GlossaryLookup;
import io.grpc.ManagedChannel;
import io.grpc.ManagedChannelBuilder;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Lab 9: active ONLY when {@code app.glossary-client.adapter=grpc}. The channel parameters (target, TLS,
 * message size) and the per-call deadline come from the configuration. The channel is closed with the application.
 */
@Configuration
@ConditionalOnProperty(prefix = "app.glossary-client", name = "adapter", havingValue = "grpc")
public class GrpcGlossaryClientConfig {

    @Bean(destroyMethod = "shutdown")
    public ManagedChannel glossaryChannel(GlossaryClientProperties properties) {
        GlossaryClientProperties.Grpc grpc = properties.getGrpc();
        ManagedChannelBuilder<?> builder = ManagedChannelBuilder.forTarget(grpc.getTarget())
                .maxInboundMessageSize((int) grpc.getMaxInboundMessageSize().toBytes());
        if (grpc.isPlaintext()) {
            builder.usePlaintext();
        } else {
            builder.useTransportSecurity();
        }
        return builder.build(); // connects lazily, on the first call
    }

    @Bean(name = GlossaryClientBeans.LOOKUP_ADAPTER, autowireCandidate = false)
    public GlossaryLookup glossaryLookupAdapter(ManagedChannel glossaryChannel, GlossaryClientProperties properties) {
        return new GrpcGlossaryLookup(glossaryChannel, properties.getGrpc().getDeadline());
    }

    @Bean(name = GlossaryClientBeans.CATALOG_ADAPTER, autowireCandidate = false)
    public GlossaryCatalog glossaryCatalogAdapter(ManagedChannel glossaryChannel, GlossaryClientProperties properties) {
        return new GrpcGlossaryCatalog(glossaryChannel, properties.getGrpc().getDeadline());
    }
}
