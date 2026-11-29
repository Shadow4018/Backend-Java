package com.java.tms.glossaryclient;

import com.java.tms.glossaryclient.grpc.GrpcGlossaryCatalog;
import com.java.tms.glossaryclient.grpc.GrpcGlossaryLookup;
import com.java.tms.glossaryclient.http.HttpGlossaryCatalog;
import com.java.tms.glossaryclient.http.HttpGlossaryLookup;
import io.grpc.ManagedChannel;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Lab 9, scenario "the adapter is chosen by a property; an unknown value stops the application at startup
 * instead of silently picking one".
 */
class GlossaryClientConfigTest {

    private static final String[] COMPLETE_CONFIGURATION = {
            "app.glossary-client.http.base-url=http://localhost:8082",
            "app.glossary-client.http.connect-timeout=2s",
            "app.glossary-client.http.read-timeout=3s",
            "app.glossary-client.grpc.target=localhost:9092",
            "app.glossary-client.grpc.plaintext=true",
            "app.glossary-client.grpc.deadline=3s",
            "app.glossary-client.grpc.max-inbound-message-size=4MB"
    };

    private final ApplicationContextRunner runner = new ApplicationContextRunner()
            .withUserConfiguration(GlossaryClientConfig.class)
            .withPropertyValues(COMPLETE_CONFIGURATION);

    @Test
    void adapterHttp_wiresTheRestAdapters_only() {
        runner.withPropertyValues("app.glossary-client.adapter=http").run(context -> {
            assertThat(context.getBean(GlossaryLookup.class)).isInstanceOf(HttpGlossaryLookup.class);
            assertThat(context.getBean(GlossaryCatalog.class)).isInstanceOf(HttpGlossaryCatalog.class);
            assertThat(context).doesNotHaveBean(ManagedChannel.class);
        });
    }

    @Test
    void adapterGrpc_wiresTheGrpcAdapters_onTheSameInterfaces() {
        runner.withPropertyValues("app.glossary-client.adapter=grpc").run(context -> {
            assertThat(context.getBean(GlossaryLookup.class)).isInstanceOf(GrpcGlossaryLookup.class);
            assertThat(context.getBean(GlossaryCatalog.class)).isInstanceOf(GrpcGlossaryCatalog.class);
            assertThat(context).hasSingleBean(ManagedChannel.class);
        });
    }

    @Test
    void adapterNameIsNotCaseSensitive() {
        runner.withPropertyValues("app.glossary-client.adapter=GRPC").run(context ->
                assertThat(context.getBean(GlossaryLookup.class)).isInstanceOf(GrpcGlossaryLookup.class));
    }

    @Test
    void unknownAdapter_failsTheStartup_insteadOfChoosingSilently() {
        runner.withPropertyValues("app.glossary-client.adapter=ftp").run(context -> {
            assertThat(context).hasFailed();
            assertThat(context.getStartupFailure()).hasStackTraceContaining("ftp");
        });
    }

    @Test
    void missingAdapter_failsTheStartup() {
        runner.run(context -> assertThat(context).hasFailed());
    }

    @Test
    void missingTimeout_failsTheStartup_nothingIsLeftToLibraryDefaults() {
        new ApplicationContextRunner()
                .withUserConfiguration(GlossaryClientConfig.class)
                .withPropertyValues(
                        "app.glossary-client.adapter=http",
                        "app.glossary-client.http.base-url=http://localhost:8082",
                        "app.glossary-client.http.connect-timeout=2s"
                        // read-timeout is missing, grpc block is missing
                )
                .run(context -> assertThat(context).hasFailed());
    }
}
