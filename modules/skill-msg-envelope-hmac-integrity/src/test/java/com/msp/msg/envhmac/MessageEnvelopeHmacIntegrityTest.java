package com.msp.msg.envhmac;

import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;

import static org.junit.jupiter.api.Assertions.*;

class MessageEnvelopeHmacIntegrityTest {

    @Test
    void signsAndVerifiesValidEnvelope() {
        var signer = new MessageEnvelopeHmacIntegrity("super-secret-key".getBytes(StandardCharsets.UTF_8));
        var env = signer.sign("m1", "order.created", 1700000000L, "{\"id\":42}");
        assertTrue(signer.verify(env));
    }

    @Test
    void rejectsTamperedPayloadOrMetadata() {
        var signer = new MessageEnvelopeHmacIntegrity("super-secret-key".getBytes(StandardCharsets.UTF_8));
        var env = signer.sign("m1", "order.created", 1700000000L, "{\"id\":42}");
        var tamperedPayload = new MessageEnvelopeHmacIntegrity.SignedEnvelope(
                env.id(), env.type(), env.timestampEpochMs(), "{\"id\":99}", env.signatureHex());
        var tamperedType = new MessageEnvelopeHmacIntegrity.SignedEnvelope(
                env.id(), "order.deleted", env.timestampEpochMs(), env.payload(), env.signatureHex());
        assertFalse(signer.verify(tamperedPayload));
        assertFalse(signer.verify(tamperedType));
    }

    @Test
    void rejectsWrongKey() {
        var s1 = new MessageEnvelopeHmacIntegrity("key-1".getBytes(StandardCharsets.UTF_8));
        var s2 = new MessageEnvelopeHmacIntegrity("key-2".getBytes(StandardCharsets.UTF_8));
        var env = s1.sign("m1", "evt", 1L, "body");
        assertFalse(s2.verify(env));
    }
}
