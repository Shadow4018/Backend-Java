package com.java.tms.glossary.grpc;

import io.grpc.Server;
import io.grpc.ServerBuilder;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.SmartLifecycle;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.util.concurrent.TimeUnit;

/**
 * Lab 9: starts the gRPC server together with the application and stops it together with it.
 *
 * <p>OFF by default: the bean exists only when {@code app.grpc.enabled=true}; the port comes from
 * {@code app.grpc.port} (no hard-coded number). A {@link SmartLifecycle} is started after all beans are
 * ready and stopped before they are destroyed, i.e. exactly with the application context.
 */
@Slf4j
@Component
@ConditionalOnProperty(prefix = "app.grpc", name = "enabled", havingValue = "true")
public class GrpcServerLifecycle implements SmartLifecycle {

    private final TermGrpcService termGrpcService;
    private final int port;

    private volatile Server server;

    public GrpcServerLifecycle(TermGrpcService termGrpcService, @Value("${app.grpc.port}") int port) {
        this.termGrpcService = termGrpcService;
        this.port = port;
    }

    @Override
    public void start() {
        try {
            server = ServerBuilder.forPort(port).addService(termGrpcService).build().start();
            log.info("gRPC server started on port {}", server.getPort());
        } catch (IOException ex) {
            // fail the whole startup rather than run without the gRPC server that was asked for
            throw new IllegalStateException("Could not start the gRPC server on port " + port, ex);
        }
    }

    @Override
    public void stop() {
        Server current = server;
        if (current == null) {
            return;
        }
        current.shutdown();
        try {
            if (!current.awaitTermination(5, TimeUnit.SECONDS)) {
                current.shutdownNow();
            }
        } catch (InterruptedException ex) {
            current.shutdownNow();
            Thread.currentThread().interrupt();
        }
        server = null;
        log.info("gRPC server stopped");
    }

    @Override
    public boolean isRunning() {
        Server current = server;
        return current != null && !current.isShutdown();
    }

    /** the real port (useful when the configured port is 0 = "any free port") */
    public int getPort() {
        Server current = server;
        return current == null ? -1 : current.getPort();
    }
}
