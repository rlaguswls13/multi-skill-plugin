package com.msp.crypto.envelope;

import org.junit.jupiter.api.Test;

import javax.crypto.AEADBadTagException;
import java.nio.charset.StandardCharsets;
import java.security.KeyException;
import java.util.Arrays;

import static org.junit.jupiter.api.Assertions.*;

class EnvelopeEncryptionEngineTest {

    @Test
    void encryptAndDecryptRoundTripWithUniquePerRecordDeks() throws Exception {
        InMemoryAesGcmKeyWrappingProvider kms = new InMemoryAesGcmKeyWrappingProvider(
                "kek-v1", InMemoryAesGcmKeyWrappingProvider.generateKek());
        EnvelopeEncryptionEngine engine = new EnvelopeEncryptionEngine(kms);

        byte[] payload = "customer-pii-record-2026".getBytes(StandardCharsets.UTF_8);
        byte[] aad = "tenant:acme|record:1001".getBytes(StandardCharsets.UTF_8);

        EncryptedEnvelope env1 = engine.encrypt(payload, aad);
        EncryptedEnvelope env2 = engine.encrypt(payload, aad);

        assertEquals("kek-v1", env1.keyId());
        assertFalse(Arrays.equals(env1.wrappedDek(), env2.wrappedDek()));
        assertFalse(Arrays.equals(env1.ciphertextWithTag(), env2.ciphertextWithTag()));
        assertArrayEquals(payload, engine.decrypt(env1, aad));
        assertArrayEquals(payload, engine.decrypt(env2, aad));
    }

    @Test
    void rewrapRotatesKekWithoutReencryptingPayloadAndDecryptsCorrectly() throws Exception {
        InMemoryAesGcmKeyWrappingProvider kms = new InMemoryAesGcmKeyWrappingProvider(
                "kek-2026-q1", InMemoryAesGcmKeyWrappingProvider.generateKek());
        EnvelopeEncryptionEngine engine = new EnvelopeEncryptionEngine(kms);

        byte[] payload = "large-document-payload".getBytes(StandardCharsets.UTF_8);
        byte[] aad = "doc-99".getBytes(StandardCharsets.UTF_8);
        EncryptedEnvelope v1 = engine.encrypt(payload, aad);
        assertFalse(engine.needsRewrap(v1));

        // Rotate active KEK to Q2
        kms.rotateActiveKey("kek-2026-q2", InMemoryAesGcmKeyWrappingProvider.generateKek());
        assertTrue(engine.needsRewrap(v1));

        EncryptedEnvelope v2 = engine.rewrap(v1);
        assertEquals("kek-2026-q2", v2.keyId());
        assertFalse(engine.needsRewrap(v2));
        // Payload IV and ciphertext must remain identical (zero payload re-encryption)
        assertArrayEquals(v1.iv(), v2.iv());
        assertArrayEquals(v1.ciphertextWithTag(), v2.ciphertextWithTag());
        assertFalse(Arrays.equals(v1.wrappedDek(), v2.wrappedDek()));

        assertArrayEquals(payload, engine.decrypt(v2, aad));
    }

    @Test
    void envelopeBase64SerializationRoundTrip() throws Exception {
        InMemoryAesGcmKeyWrappingProvider kms = new InMemoryAesGcmKeyWrappingProvider(
                "kms/prod/key-1", InMemoryAesGcmKeyWrappingProvider.generateKek());
        EnvelopeEncryptionEngine engine = new EnvelopeEncryptionEngine(kms);

        byte[] payload = "serialized-envelope-secret".getBytes(StandardCharsets.UTF_8);
        byte[] aad = "audit-v1".getBytes(StandardCharsets.UTF_8);
        EncryptedEnvelope original = engine.encrypt(payload, aad);

        String encoded = original.toBase64();
        EncryptedEnvelope decoded = EncryptedEnvelope.fromBase64(encoded);

        assertEquals(original.keyId(), decoded.keyId());
        assertArrayEquals(original.wrappedDek(), decoded.wrappedDek());
        assertArrayEquals(original.iv(), decoded.iv());
        assertArrayEquals(original.ciphertextWithTag(), decoded.ciphertextWithTag());
        assertArrayEquals(payload, engine.decrypt(decoded, aad));
    }

    @Test
    void tamperedPayloadAadOrWrappedDekFailsDecryption() throws Exception {
        InMemoryAesGcmKeyWrappingProvider kms = new InMemoryAesGcmKeyWrappingProvider(
                "kek-v1", InMemoryAesGcmKeyWrappingProvider.generateKek());
        EnvelopeEncryptionEngine engine = new EnvelopeEncryptionEngine(kms);

        byte[] aad = "ctx-a".getBytes(StandardCharsets.UTF_8);
        EncryptedEnvelope env = engine.encrypt("secret-data".getBytes(StandardCharsets.UTF_8), aad);

        // Wrong AAD
        assertThrows(AEADBadTagException.class,
                () -> engine.decrypt(env, "ctx-b".getBytes(StandardCharsets.UTF_8)));

        // Tampered ciphertext
        byte[] badCt = env.ciphertextWithTag();
        badCt[0] ^= 0x01;
        EncryptedEnvelope badCtEnv = new EncryptedEnvelope(env.keyId(), env.wrappedDek(), env.iv(), badCt);
        assertThrows(AEADBadTagException.class, () -> engine.decrypt(badCtEnv, aad));

        // Tampered wrapped DEK
        byte[] badDek = env.wrappedDek();
        badDek[badDek.length - 1] ^= 0x01;
        EncryptedEnvelope badDekEnv = new EncryptedEnvelope(env.keyId(), badDek, env.iv(), env.ciphertextWithTag());
        assertThrows(AEADBadTagException.class, () -> engine.decrypt(badDekEnv, aad));
    }

    @Test
    void unknownKekIdFailsUnwrap() throws Exception {
        InMemoryAesGcmKeyWrappingProvider kmsA = new InMemoryAesGcmKeyWrappingProvider(
                "kek-a", InMemoryAesGcmKeyWrappingProvider.generateKek());
        InMemoryAesGcmKeyWrappingProvider kmsB = new InMemoryAesGcmKeyWrappingProvider(
                "kek-b", InMemoryAesGcmKeyWrappingProvider.generateKek());

        EncryptedEnvelope env = new EnvelopeEncryptionEngine(kmsA).encrypt("hello".getBytes(StandardCharsets.UTF_8), null);
        assertThrows(KeyException.class, () -> new EnvelopeEncryptionEngine(kmsB).decrypt(env, null));
    }

    @Test
    void rejectsInvalidKeysNullArgumentsAndMalformedEnvelope() {
        assertThrows(IllegalArgumentException.class,
                () -> new InMemoryAesGcmKeyWrappingProvider("k1", new byte[16]));
        assertThrows(IllegalArgumentException.class,
                () -> new EnvelopeEncryptionEngine(null));
        assertThrows(IllegalArgumentException.class,
                () -> EncryptedEnvelope.fromBytes(new byte[]{2, 0, 1, 'a'}));
        assertThrows(IllegalArgumentException.class,
                () -> EncryptedEnvelope.fromBase64("  "));
    }
}
