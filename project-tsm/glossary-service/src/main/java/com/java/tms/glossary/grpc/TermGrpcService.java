package com.java.tms.glossary.grpc;

import com.java.tms.contracts.glossary.GetTermRequest;
import com.java.tms.contracts.glossary.ListTermsReply;
import com.java.tms.contracts.glossary.ListTermsRequest;
import com.java.tms.contracts.glossary.TermReply;
import com.java.tms.contracts.glossary.TermServiceGrpc;
import com.java.tms.glossary.dto.GlossaryTermResponse;
import com.java.tms.glossary.exception.GlossaryTermNotFoundException;
import com.java.tms.glossary.service.GlossaryTermService;
import io.grpc.Status;
import io.grpc.stub.StreamObserver;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

/**
 * Lab 9: the gRPC face of the glossary. It does nothing but translate between the protobuf messages and
 * {@link GlossaryTermService}, the same service the REST controller uses.
 *
 * <p>A term that does not exist is answered with the gRPC status {@code NOT_FOUND}.
 * Exists only when {@code app.grpc.enabled=true}.
 */
@Slf4j
@Component
@RequiredArgsConstructor
@ConditionalOnProperty(prefix = "app.grpc", name = "enabled", havingValue = "true")
public class TermGrpcService extends TermServiceGrpc.TermServiceImplBase {

    private final GlossaryTermService glossaryTermService;

    @Override
    public void getTerm(GetTermRequest request, StreamObserver<TermReply> responseObserver) {
        try {
            responseObserver.onNext(toReply(glossaryTermService.findByTerm(request.getTerm())));
            responseObserver.onCompleted();
        } catch (GlossaryTermNotFoundException ex) {
            responseObserver.onError(Status.NOT_FOUND.withDescription(ex.getMessage()).asRuntimeException());
        } catch (IllegalArgumentException ex) {
            responseObserver.onError(Status.INVALID_ARGUMENT.withDescription(ex.getMessage()).asRuntimeException());
        } catch (RuntimeException ex) {
            log.error("gRPC GetTerm failed", ex);
            responseObserver.onError(Status.INTERNAL.withDescription("Internal error").asRuntimeException());
        }
    }

    @Override
    public void listTerms(ListTermsRequest request, StreamObserver<ListTermsReply> responseObserver) {
        try {
            ListTermsReply.Builder reply = ListTermsReply.newBuilder();
            glossaryTermService.listAll().forEach(term -> reply.addTerms(toReply(term)));
            responseObserver.onNext(reply.build());
            responseObserver.onCompleted();
        } catch (RuntimeException ex) {
            log.error("gRPC ListTerms failed", ex);
            responseObserver.onError(Status.INTERNAL.withDescription("Internal error").asRuntimeException());
        }
    }

    private static TermReply toReply(GlossaryTermResponse term) {
        return TermReply.newBuilder()
                .setId(term.getId() == null ? 0 : term.getId())
                .setTerm(term.getTerm())
                .setTranslation(term.getTranslation())
                // protobuf strings can not be null
                .setDescription(term.getDescription() == null ? "" : term.getDescription())
                .build();
    }
}
