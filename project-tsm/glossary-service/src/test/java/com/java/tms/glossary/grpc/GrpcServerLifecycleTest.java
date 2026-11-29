package com.java.tms.glossary.grpc;

import com.java.tms.glossary.service.GlossaryTermService;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;

/** Lab 9: the gRPC server is OFF by default, switched on by a property, and tied to the application lifecycle. */
class GrpcServerLifecycleTest {

    private final ApplicationContextRunner runner = new ApplicationContextRunner()
            .withBean(GlossaryTermService.class, () -> mock(GlossaryTermService.class))
            .withUserConfiguration(TermGrpcService.class, GrpcServerLifecycle.class);

    @Test
    void byDefault_noGrpcServerAtAll() {
        runner.run(context -> {
            assertThat(context).doesNotHaveBean(GrpcServerLifecycle.class);
            assertThat(context).doesNotHaveBean(TermGrpcService.class);
        });
    }

    @Test
    void enabledFalse_noGrpcServer() {
        runner.withPropertyValues("app.grpc.enabled=false", "app.grpc.port=0")
                .run(context -> assertThat(context).doesNotHaveBean(GrpcServerLifecycle.class));
    }

    @Test
    void enabledTrue_serverRunsOnTheConfiguredPort_andStopsWithTheContext() {
        GrpcServerLifecycle[] captured = new GrpcServerLifecycle[1];

        runner.withPropertyValues("app.grpc.enabled=true", "app.grpc.port=0") // 0 = any free port
                .run(context -> {
                    GrpcServerLifecycle lifecycle = context.getBean(GrpcServerLifecycle.class);
                    captured[0] = lifecycle;
                    assertThat(lifecycle.isRunning()).isTrue();
                    assertThat(lifecycle.getPort()).isPositive();
                });

        // the context is closed now -> the server was stopped with it
        assertThat(captured[0].isRunning()).isFalse();
    }
}
