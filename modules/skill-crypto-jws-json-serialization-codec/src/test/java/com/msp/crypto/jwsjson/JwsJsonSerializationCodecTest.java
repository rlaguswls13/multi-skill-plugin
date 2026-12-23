package com.msp.crypto.jwsjson;

import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class JwsJsonSerializationCodecTest {

    @Test
    void signsParsesAndVerifiesFlattenedJwsJson() {
        byte[] key = "super-secret-hs256-key-32-bytes!".getBytes(StandardCharsets.UTF_8);
        String jws = JwsJsonSerializationCodec.signFlattenedHs256("{\"sub\":\"u1\"}", key, "k1");
        var doc = JwsJsonSerializationCodec.parse(jws);
        assertEquals("{\"sub\":\"u1\"}", doc.payloadUtf8());
        assertTrue(JwsJsonSerializationCodec.verifyAnyHs256(doc, key));
        assertFalse(JwsJsonSerializationCodec.verifyAnyHs256(doc, "wrong-key".getBytes(StandardCharsets.UTF_8)));
    }

    @Test
    void parsesGeneralMultiSignatureJwsJson() {
        byte[] key1 = "key-one-secret-0123456789abcdef!".getBytes(StandardCharsets.UTF_8);
        byte[] key2 = "key-two-secret-0123456789abcdef!".getBytes(StandardCharsets.UTF_8);
        var d1 = JwsJsonSerializationCodec.parse(JwsJsonSerializationCodec.signFlattenedHs256("hello", key1, "k1"));
        var d2 = JwsJsonSerializationCodec.parse(JwsJsonSerializationCodec.signFlattenedHs256("hello", key2, "k2"));
        String general = JwsJsonSerializationCodec.toGeneralJson(
                d1.payloadB64(), List.of(d1.signatures().get(0), d2.signatures().get(0)));
        var parsed = JwsJsonSerializationCodec.parse(general);
        assertEquals(2, parsed.signatures().size());
        assertTrue(JwsJsonSerializationCodec.verifyAnyHs256(parsed, key2));
    }

    @Test
    void rejectsMalformedJwsJson() {
        assertThrows(IllegalArgumentException.class, () -> JwsJsonSerializationCodec.parse("{}"));
    }
}
