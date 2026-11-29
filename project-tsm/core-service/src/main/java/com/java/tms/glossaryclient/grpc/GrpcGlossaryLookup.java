package com.java.tms.glossaryclient.grpc;

import com.java.tms.contracts.glossary.GetTermRequest;
import com.java.tms.contracts.glossary.TermReply;
import com.java.tms.contracts.glossary.TermServiceGrpc;
import com.java.tms.glossaryclient.GlossaryLookup;
import com.java.tms.glossaryclient.GlossaryTermInfo;
import com.java.tms.glossaryclient.GlossaryTermNotFoundException;
import com.java.tms.glossaryclient.GlossaryUnavailableException;
import io.grpc.ManagedChannel;
import io.grpc.Status;
import io.grpc.StatusRuntimeException;

import java.time.Duration;
import java.util.concurrent.TimeUnit;

/**
 * Lab 9: gRPC adapter of {@link GlossaryLookup} - the SECOND implementation of the same port. Every call
 * gets its own deadline; NOT_FOUND -> not found; any other status (UNAVAILABLE, DEADLINE_EXCEEDED, INTERNAL...)
 * -> unavailable. {@link StatusRuntimeException} never leaves this class.
 */
public class GrpcGlossaryLookup implements GlossaryLookup {

    private final TermServiceGrpc.TermServiceBlockingStub stub;
    private final Duration deadline;

    public GrpcGlossaryLookup(ManagedChannel channel, Duration deadline) {
        this.stub = TermServiceGrpc.newBlockingStub(channel);
        this.deadline = deadline;
    }

    @Override
    public GlossaryTermInfo findByTerm(String term) {
        try {
            // the deadline is absolute from the moment of this call, so a stub is derived per call
            TermReply reply = stub.withDeadlineAfter(deadline.toMillis(), TimeUnit.MILLISECONDS)
                    .getTerm(GetTermRequest.newBuilder().setTerm(term).build());
            return new GlossaryTermInfo(reply.getId(), reply.getTerm(), reply.getTranslation(), reply.getDescription());
        } catch (StatusRuntimeException ex) {
            if (ex.getStatus().getCode() == Status.Code.NOT_FOUND) {
                throw new GlossaryTermNotFoundException(term);
            }
            throw new GlossaryUnavailableException(
                    "Glossary service is unavailable (gRPC " + ex.getStatus().getCode() + ")", ex);
        }
    }
}
