package com.java.tms.glossary.grpc;

import com.java.tms.contracts.glossary.GetTermRequest;
import com.java.tms.contracts.glossary.ListTermsReply;
import com.java.tms.contracts.glossary.ListTermsRequest;
import com.java.tms.contracts.glossary.TermReply;
import com.java.tms.contracts.glossary.TermServiceGrpc;
import com.java.tms.glossary.dto.GlossaryTermResponse;
import com.java.tms.glossary.exception.GlossaryTermNotFoundException;
import com.java.tms.glossary.service.GlossaryTermService;
import io.grpc.ManagedChannel;
import io.grpc.ManagedChannelBuilder;
import io.grpc.Server;
import io.grpc.ServerBuilder;
import io.grpc.Status;
import io.grpc.StatusRuntimeException;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.util.List;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/** Lab 9, gRPC server: a real server on a free port, a real client channel, a mocked GlossaryTermService. */
class TermGrpcServiceTest {

    private GlossaryTermService glossaryTermService;
    private Server server;
    private ManagedChannel channel;
    private TermServiceGrpc.TermServiceBlockingStub stub;

    @BeforeEach
    void startServer() throws IOException {
        glossaryTermService = mock(GlossaryTermService.class);
        server = ServerBuilder.forPort(0).addService(new TermGrpcService(glossaryTermService)).build().start();
        channel = ManagedChannelBuilder.forAddress("localhost", server.getPort()).usePlaintext().build();
        stub = TermServiceGrpc.newBlockingStub(channel).withDeadlineAfter(10, TimeUnit.SECONDS);
    }

    @AfterEach
    void stopServer() throws InterruptedException {
        channel.shutdownNow().awaitTermination(5, TimeUnit.SECONDS);
        server.shutdownNow().awaitTermination(5, TimeUnit.SECONDS);
    }

    @Test
    void getTerm_existingTerm_returnsItsData() {
        when(glossaryTermService.findByTerm("sinner"))
                .thenReturn(new GlossaryTermResponse(1, "Sinner", "Грішник", "Головні герої гри"));

        TermReply reply = stub.getTerm(GetTermRequest.newBuilder().setTerm("sinner").build());

        assertThat(reply.getId()).isEqualTo(1);
        assertThat(reply.getTerm()).isEqualTo("Sinner");
        assertThat(reply.getTranslation()).isEqualTo("Грішник");
        assertThat(reply.getDescription()).isEqualTo("Головні герої гри");
    }

    @Test
    void getTerm_termWithoutDescription_returnsEmptyDescriptionNotAnError() {
        when(glossaryTermService.findByTerm("Ego")).thenReturn(new GlossaryTermResponse(2, "Ego", "Его", null));

        assertThat(stub.getTerm(GetTermRequest.newBuilder().setTerm("Ego").build()).getDescription()).isEmpty();
    }

    @Test
    void getTerm_unknownTerm_isAnsweredWithStatusNotFound() {
        when(glossaryTermService.findByTerm("missing")).thenThrow(new GlossaryTermNotFoundException("missing"));

        assertThatThrownBy(() -> stub.getTerm(GetTermRequest.newBuilder().setTerm("missing").build()))
                .isInstanceOfSatisfying(StatusRuntimeException.class,
                        ex -> assertThat(ex.getStatus().getCode()).isEqualTo(Status.Code.NOT_FOUND));
    }

    @Test
    void getTerm_blankTerm_isInvalidArgument() {
        when(glossaryTermService.findByTerm("")).thenThrow(new IllegalArgumentException("term must not be blank"));

        assertThatThrownBy(() -> stub.getTerm(GetTermRequest.newBuilder().setTerm("").build()))
                .isInstanceOfSatisfying(StatusRuntimeException.class,
                        ex -> assertThat(ex.getStatus().getCode()).isEqualTo(Status.Code.INVALID_ARGUMENT));
    }

    @Test
    void getTerm_unexpectedFailure_isInternalWithoutLeakingDetails() {
        when(glossaryTermService.findByTerm("boom")).thenThrow(new IllegalStateException("db password is xyz"));

        assertThatThrownBy(() -> stub.getTerm(GetTermRequest.newBuilder().setTerm("boom").build()))
                .isInstanceOfSatisfying(StatusRuntimeException.class, ex -> {
                    assertThat(ex.getStatus().getCode()).isEqualTo(Status.Code.INTERNAL);
                    assertThat(ex.getStatus().getDescription()).doesNotContain("xyz");
                });
    }

    @Test
    void listTerms_returnsEveryTerm() {
        when(glossaryTermService.listAll()).thenReturn(List.of(
                new GlossaryTermResponse(1, "Sinner", "Грішник", "d"),
                new GlossaryTermResponse(2, "Ego", "Его", null)));

        ListTermsReply reply = stub.listTerms(ListTermsRequest.getDefaultInstance());

        assertThat(reply.getTermsList()).extracting(TermReply::getTerm).containsExactly("Sinner", "Ego");
    }
}
