package com.java.tms.glossaryclient;

import com.java.tms.glossaryclient.grpc.GrpcGlossaryClientConfig;
import com.java.tms.glossaryclient.http.HttpGlossaryClientConfig;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Import;

/**
 * Lab 9: entry point of the glossary client. Always binds (and validates) the properties - so an unknown
 * {@code adapter} value stops the application at startup - and imports both adapter configurations, of
 * which exactly one is switched on by {@code app.glossary-client.adapter}.
 */
@Configuration
@EnableConfigurationProperties(GlossaryClientProperties.class)
@Import({HttpGlossaryClientConfig.class, GrpcGlossaryClientConfig.class, UnknownAdapterConfig.class})
public class GlossaryClientConfig {
}
