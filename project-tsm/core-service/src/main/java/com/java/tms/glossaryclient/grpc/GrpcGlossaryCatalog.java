package com.java.tms.glossaryclient.grpc;

import com.java.tms.contracts.glossary.ListTermsRequest;
import com.java.tms.contracts.glossary.TermServiceGrpc;
import com.java.tms.glossaryclient.GlossaryCatalog;
import com.java.tms.glossaryclient.GlossaryTermInfo;
import com.java.tms.glossaryclient.GlossaryUnavailableException;
import io.grpc.ManagedChannel;
import io.grpc.StatusRuntimeException;

import java.time.Duration;
import java.util.List;
import java.util.concurrent.TimeUnit;

/** Lab 9: gRPC adapter of {@link GlossaryCatalog}; every gRPC failure becomes {@link GlossaryUnavailableException}. */
public class GrpcGlossaryCatalog implements GlossaryCatalog {

    private final TermServiceGrpc.TermServiceBlockingStub stub;
    private final Duration deadline;

    public GrpcGlossaryCatalog(ManagedChannel channel, Duration deadline) {
        this.stub = TermServiceGrpc.newBlockingStub(channel);
        this.deadline = deadline;
    }

    @Override
    public List<GlossaryTermInfo> listAll() {
        try {
            return stub.withDeadlineAfter(deadline.toMillis(), TimeUnit.MILLISECONDS)
                    .listTerms(ListTermsRequest.getDefaultInstance())
                    .getTermsList().stream()
                    .map(t -> new GlossaryTermInfo(t.getId(), t.getTerm(), t.getTranslation(), t.getDescription()))
                    .toList();
        } catch (StatusRuntimeException ex) {
            throw new GlossaryUnavailableException(
                    "Glossary service is unavailable (gRPC " + ex.getStatus().getCode() + ")", ex);
        }
    }
}
