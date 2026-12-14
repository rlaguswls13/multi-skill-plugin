package com.msp.crypto.ed25519;

import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;
import java.security.KeyPair;
import java.security.PrivateKey;
import java.security.PublicKey;

import static org.junit.jupiter.api.Assertions.*;

class Ed25519SignatureLiteTest {

    @Test
    void generatesKeyPairAndSignsAndVerifiesBytes() {
        KeyPair kp = Ed25519SignatureLite.generateKeyPair();
        byte[] msg = "hello ed25519".getBytes(StandardCharsets.UTF_8);
        byte[] sig = Ed25519SignatureLite.sign(msg, kp.getPrivate());

        assertEquals(64, sig.length);
        assertTrue(Ed25519SignatureLite.verify(msg, sig, kp.getPublic()));
    }

    @Test
    void rejectsTamperedMessageOrWrongKey() {
        KeyPair kp1 = Ed25519SignatureLite.generateKeyPair();
        KeyPair kp2 = Ed25519SignatureLite.generateKeyPair();
        byte[] msg = "contract-v1".getBytes(StandardCharsets.UTF_8);
        byte[] sig = Ed25519SignatureLite.sign(msg, kp1.getPrivate());

        assertFalse(Ed25519SignatureLite.verify("contract-v2".getBytes(StandardCharsets.UTF_8), sig, kp1.getPublic()));
        assertFalse(Ed25519SignatureLite.verify(msg, sig, kp2.getPublic()));
    }

    @Test
    void signsAndVerifiesBase64Url() {
        KeyPair kp = Ed25519SignatureLite.generateKeyPair();
        String sig = Ed25519SignatureLite.signBase64Url("payload-123", kp.getPrivate());

        assertTrue(Ed25519SignatureLite.verifyBase64Url("payload-123", sig, kp.getPublic()));
        assertFalse(Ed25519SignatureLite.verifyBase64Url("payload-123", "not-valid-base64!!!", kp.getPublic()));
    }

    @Test
    void roundTripsPublicAndPrivateKeysViaBase64Url() {
        KeyPair kp = Ed25519SignatureLite.generateKeyPair();
        String pubStr = Ed25519SignatureLite.encodePublicKeyBase64Url(kp.getPublic());
        String privStr = Ed25519SignatureLite.encodePrivateKeyBase64Url(kp.getPrivate());

        PublicKey restoredPub = Ed25519SignatureLite.decodePublicKeyBase64Url(pubStr);
        PrivateKey restoredPriv = Ed25519SignatureLite.decodePrivateKeyBase64Url(privStr);

        String sig = Ed25519SignatureLite.signBase64Url("roundtrip", restoredPriv);
        assertTrue(Ed25519SignatureLite.verifyBase64Url("roundtrip", sig, restoredPub));
    }

    @Test
    void rejectsMalformedKeyAndShortSignature() {
        KeyPair kp = Ed25519SignatureLite.generateKeyPair();
        assertFalse(Ed25519SignatureLite.verify("a".getBytes(StandardCharsets.UTF_8), new byte[10], kp.getPublic()));
        assertThrows(IllegalArgumentException.class, () -> Ed25519SignatureLite.decodePublicKeyBase64Url("AAAA"));
        assertThrows(IllegalArgumentException.class, () -> Ed25519SignatureLite.decodePrivateKeyBase64Url("AAAA"));
    }
}
