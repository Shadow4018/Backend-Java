package com.java.tms.glossaryclient;

import com.java.tms.contracts.glossary.GetTermRequest;
import com.java.tms.contracts.glossary.ListTermsReply;
import com.java.tms.contracts.glossary.ListTermsRequest;
import com.java.tms.contracts.glossary.TermReply;
import com.java.tms.contracts.glossary.TermServiceGrpc;
import com.java.tms.glossaryclient.grpc.GrpcGlossaryCatalog;
import com.java.tms.glossaryclient.grpc.GrpcGlossaryLookup;
import io.grpc.ManagedChannel;
import io.grpc.ManagedChannelBuilder;
import io.grpc.Server;
import io.grpc.ServerBuilder;
import io.grpc.Status;
import io.grpc.stub.StreamObserver;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.time.Duration;
import java.util.List;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Lab 9, the gRPC adapters against a fake gRPC glossary on a free port: success, NOT_FOUND, every other status,
 * an exceeded deadline and a server that is gone - all of them arrive as the application's own exceptions.
 */
class GrpcGlossaryClientTest {

    /** a programmable fake of the glossary's gRPC server */
    static class FakeTermService extends TermServiceGrpc.TermServiceImplBase {
        volatile Status failWith;
        volatile long delayMs;

        @Override
        public void getTerm(GetTermRequest request, StreamObserver<TermReply> observer) {
            pause();
            if (failWith != null) {
                observer.onError(failWith.asRuntimeException());
                return;
            }
            observer.onNext(reply(1, request.getTerm(), "Грішник", "Головні герої гри"));
            observer.onCompleted();
        }

        @Override
        public void listTerms(ListTermsRequest request, StreamObserver<ListTermsReply> observer) {
            pause();
            if (failWith != null) {
                observer.onError(failWith.asRuntimeException());
                return;
            }
            observer.onNext(ListTermsReply.newBuilder()
                    .addTerms(reply(1, "Sinner", "Грішник", ""))
                    .addTerms(reply(2, "Ego", "Его", "")).build());
            observer.onCompleted();
        }

        private void pause() {
            if (delayMs > 0) {
                try {
                    Thread.sleep(delayMs);
                } catch (InterruptedException ex) {
                    Thread.currentThread().interrupt();
                }
            }
        }

        private static TermReply reply(int id, String term, String translation, String description) {
            return TermReply.newBuilder().setId(id).setTerm(term).setTranslation(translation)
                    .setDescription(description).build();
        }
    }

    private final FakeTermService fake = new FakeTermService();
    private Server server;
    private ManagedChannel channel;
    private GlossaryLookup lookup;
    private GlossaryCatalog catalog;

    @BeforeEach
    void startFakeGlossary() throws IOException {
        server = ServerBuilder.forPort(0).addService(fake).build().start();
        channel = ManagedChannelBuilder.forAddress("localhost", server.getPort()).usePlaintext().build();
        // Warm-up: the FIRST gRPC call in a JVM loads Netty/protobuf classes and can take longer than the 500 ms
        // deadline below when the machine is busy (e.g. after hundreds of Spring tests) - that made the first test flaky.
        TermServiceGrpc.newBlockingStub(channel).withDeadlineAfter(10, TimeUnit.SECONDS)
                .getTerm(GetTermRequest.newBuilder().setTerm("warm-up").build());
        Duration deadline = Duration.ofMillis(500);
        lookup = new GrpcGlossaryLookup(channel, deadline);
        catalog = new GrpcGlossaryCatalog(channel, deadline);
    }

    @AfterEach
    void stopEverything() throws InterruptedException {
        channel.shutdownNow().awaitTermination(5, TimeUnit.SECONDS);
        server.shutdownNow().awaitTermination(5, TimeUnit.SECONDS);
    }

    @Test
    void findByTerm_knownTerm_returnsTheTerm() {
        GlossaryTermInfo term = lookup.findByTerm("Sinner");

        assertThat(term).isEqualTo(new GlossaryTermInfo(1, "Sinner", "Грішник", "Головні герої гри"));
    }

    @Test
    void findByTerm_statusNotFound_becomesGlossaryTermNotFoundException() {
        fake.failWith = Status.NOT_FOUND;

        assertThatThrownBy(() -> lookup.findByTerm("nope")).isInstanceOf(GlossaryTermNotFoundException.class);
    }

    @Test
    void findByTerm_anyOtherStatus_becomesGlossaryUnavailableException() {
        for (Status status : List.of(Status.INTERNAL, Status.UNAVAILABLE, Status.UNKNOWN,
                Status.INVALID_ARGUMENT, Status.PERMISSION_DENIED)) {
            fake.failWith = status;

            assertThatThrownBy(() -> lookup.findByTerm("x"))
                    .as("gRPC %s", status.getCode())
                    .isInstanceOf(GlossaryUnavailableException.class);
        }
    }

    @Test
    void findByTerm_serverSlowerThanTheDeadline_failsFastAsUnavailable() {
        fake.delayMs = 3000;

        long started = System.nanoTime();
        assertThatThrownBy(() -> lookup.findByTerm("Sinner"))
                .isInstanceOf(GlossaryUnavailableException.class)
                .hasMessageContaining("DEADLINE_EXCEEDED");
        long elapsedMs = (System.nanoTime() - started) / 1_000_000;

        assertThat(elapsedMs).isLessThan(2500); // deadline is 500 ms: we did not wait for the 3 s
    }

    @Test
    void findByTerm_serverIsGone_becomesGlossaryUnavailableException() throws InterruptedException {
        server.shutdownNow().awaitTermination(5, TimeUnit.SECONDS);

        assertThatThrownBy(() -> lookup.findByTerm("Sinner")).isInstanceOf(GlossaryUnavailableException.class);
    }

    @Test
    void listAll_returnsAllTerms() {
        assertThat(catalog.listAll()).extracting(GlossaryTermInfo::term).containsExactly("Sinner", "Ego");
    }

    @Test
    void listAll_failure_becomesGlossaryUnavailableException() {
        fake.failWith = Status.INTERNAL;

        assertThatThrownBy(() -> catalog.listAll()).isInstanceOf(GlossaryUnavailableException.class);
    }
}
