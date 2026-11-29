package com.java.tms.glossaryclient;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.Getter;
import lombok.Setter;
import org.hibernate.validator.constraints.time.DurationMin;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.util.unit.DataSize;
import org.springframework.validation.annotation.Validated;

import java.time.Duration;

/**
 * Lab 9: everything about calling the glossary service comes from configuration
 * ({@code app.glossary-client.*} in application.yml, overridable through environment variables).
 *
 * <p>There are deliberately NO defaults here: addresses, timeouts and the deadline must be written in the
 * configuration, so nobody relies on library defaults (for HTTP those are "wait forever"). A missing or invalid
 * value, e.g. {@code adapter: ftp}, fails the application at startup instead of picking an adapter silently.
 */
@Getter
@Setter
@Validated
@ConfigurationProperties(prefix = "app.glossary-client")
public class GlossaryClientProperties {

    /** Which adapter implements the ports. Binding an unknown value fails the startup. */
    public enum Adapter {
        HTTP,
        GRPC
    }

    @NotNull
    private Adapter adapter;

    @Valid
    @NotNull
    private Http http = new Http();

    @Valid
    @NotNull
    private Grpc grpc = new Grpc();

    @Getter
    @Setter
    public static class Http {
        @NotBlank
        private String baseUrl;
        /** time allowed to establish the TCP connection */
        @NotNull
        @DurationMin(millis = 1)
        private Duration connectTimeout;
        /** time allowed to wait for the data once connected */
        @NotNull
        @DurationMin(millis = 1)
        private Duration readTimeout;
    }

    @Getter
    @Setter
    public static class Grpc {
        /** host:port of the gRPC server */
        @NotBlank
        private String target;
        private boolean plaintext;
        /** the time limit of EVERY call (gRPC deadline) */
        @NotNull
        @DurationMin(millis = 1)
        private Duration deadline;
        @NotNull
        private DataSize maxInboundMessageSize;
    }
}
