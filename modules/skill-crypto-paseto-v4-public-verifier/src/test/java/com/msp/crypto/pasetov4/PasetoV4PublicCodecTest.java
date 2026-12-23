package com.msp.crypto.pasetov4;

import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PasetoV4PublicCodecTest {

    @Test
    void signsAndVerifiesTokenWithFooterAndImplicitAssertion() {
        var kp = PasetoV4PublicCodec.generateEd25519KeyPair();
        byte[] payload = "{\"sub\":\"alice\"}".getBytes(StandardCharsets.UTF_8);
        byte[] footer = "{\"kid\":\"k1\"}".getBytes(StandardCharsets.UTF_8);
        byte[] implicit = "tenant-a".getBytes(StandardCharsets.UTF_8);

        String token = PasetoV4PublicCodec.sign(payload, kp.getPrivate(), footer, implicit);
        assertTrue(token.startsWith("v4.public."));
        var verified = PasetoV4PublicCodec.verify(token, kp.getPublic(), implicit);
        assertEquals("{\"sub\":\"alice\"}", verified.payloadUtf8());
        assertEquals("{\"kid\":\"k1\"}", verified.footerUtf8());
    }

    @Test
    void rejectsWrongImplicitAssertionOrTamperedToken() {
        var kp = PasetoV4PublicCodec.generateEd25519KeyPair();
        String token = PasetoV4PublicCodec.sign(
                "data".getBytes(StandardCharsets.UTF_8), kp.getPrivate(), null, "ctx1".getBytes(StandardCharsets.UTF_8));
        assertThrows(SecurityException.class, () ->
                PasetoV4PublicCodec.verify(token, kp.getPublic(), "ctx2".getBytes(StandardCharsets.UTF_8)));
    }

    @Test
    void rejectsWrongHeaderPrefix() {
        var kp = PasetoV4PublicCodec.generateEd25519KeyPair();
        assertThrows(IllegalArgumentException.class, () -> PasetoV4PublicCodec.verify("v2.public.abc", kp.getPublic(), null));
    }
}
