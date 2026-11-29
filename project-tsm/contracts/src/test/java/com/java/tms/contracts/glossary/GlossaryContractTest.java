package com.java.tms.contracts.glossary;

import com.google.protobuf.InvalidProtocolBufferException;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/** The classes below do not exist in the repository: they are generated from glossary.proto at build time. */
class GlossaryContractTest {

    @Test
    void generatedMessages_surviveSerialization() throws InvalidProtocolBufferException {
        TermReply reply = TermReply.newBuilder()
                .setId(1).setTerm("Sinner").setTranslation("Грішник").setDescription("").build();

        TermReply parsed = TermReply.parseFrom(reply.toByteArray());

        assertThat(parsed).isEqualTo(reply);
        assertThat(parsed.getTranslation()).isEqualTo("Грішник");
    }

    @Test
    void generatedService_exposesBothRpcMethods() {
        assertThat(TermServiceGrpc.getServiceDescriptor().getMethods())
                .extracting(m -> m.getBareMethodName())
                .containsExactlyInAnyOrder("GetTerm", "ListTerms");
    }
}
