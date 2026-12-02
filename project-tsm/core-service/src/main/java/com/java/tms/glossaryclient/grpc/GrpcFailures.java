package com.java.tms.glossaryclient.grpc;

import com.java.tms.glossaryclient.GlossaryTransientException;
import com.java.tms.glossaryclient.GlossaryUnavailableException;
import io.grpc.Status;
import io.grpc.StatusRuntimeException;

import java.util.EnumSet;
import java.util.Set;

/** Lab 10: which gRPC statuses MAY be temporary (retryable) and which are final. */
final class GrpcFailures {

    private static final Set<Status.Code> TRANSIENT = EnumSet.of(Status.Code.UNAVAILABLE,
            Status.Code.DEADLINE_EXCEEDED, Status.Code.RESOURCE_EXHAUSTED, Status.Code.ABORTED, Status.Code.INTERNAL);

    private GrpcFailures() {
    }

    static GlossaryUnavailableException unavailable(StatusRuntimeException ex) {
        Status.Code code = ex.getStatus().getCode();
        String message = "Glossary service is unavailable (gRPC " + code + ")";
        return TRANSIENT.contains(code)
                ? new GlossaryTransientException(message, ex)
                : new GlossaryUnavailableException(message, ex);
    }
}
