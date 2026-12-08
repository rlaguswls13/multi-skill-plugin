package com.msp.crypto.aesgcmsiv;

import org.junit.jupiter.api.Test;

import javax.crypto.AEADBadTagException;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;

import static org.junit.jupiter.api.Assertions.*;

class AesGcmSivLiteTest {

    private static final byte[] KEY_256 = "0123456789abcdef0123456789abcdef".getBytes(StandardCharsets.US_ASCII);
    private static final byte[] KEY_128 = "0123456789abcdef".getBytes(StandardCharsets.US_ASCII);
    private static final byte[] NONCE = "nonce-12byte".getBytes(StandardCharsets.US_ASCII);

    @Test
    void encryptAndDecryptRoundTripWithAes256AndAes128() throws Exception {
        byte[] plaintext = "deterministic-record-payload".getBytes(StandardCharsets.UTF_8);
        byte[] aad = "tenant:acme|table:users".getBytes(StandardCharsets.UTF_8);

        AesGcmSivCiphertext sealed256 = AesGcmSivLite.encrypt(KEY_256, NONCE, plaintext, aad);
        assertEquals(12, sealed256.syntheticIv().length);
        assertEquals(plaintext.length + 16, sealed256.ciphertextWithTag().length);
        assertArrayEquals(plaintext, AesGcmSivLite.decrypt(KEY_256, NONCE, sealed256, aad));

        AesGcmSivCiphertext sealed128 = AesGcmSivLite.encrypt(KEY_128, NONCE, plaintext, null);
        assertArrayEquals(plaintext, AesGcmSivLite.decrypt(KEY_128, NONCE, sealed128, null));
    }

    @Test
    void identicalInputsProduceDeterministicCiphertext() throws Exception {
        byte[] plaintext = "alice@example.com".getBytes(StandardCharsets.UTF_8);
        byte[] aad = "email-column".getBytes(StandardCharsets.UTF_8);

        AesGcmSivCiphertext first = AesGcmSivLite.encrypt(KEY_256, NONCE, plaintext, aad);
        AesGcmSivCiphertext second = AesGcmSivLite.encrypt(KEY_256, NONCE, plaintext, aad);

        assertArrayEquals(first.syntheticIv(), second.syntheticIv());
        assertArrayEquals(first.ciphertextWithTag(), second.ciphertextWithTag());
        assertEquals(first.toBase64(), second.toBase64());
    }

    @Test
    void nonceReuseWithDifferentPlaintextsProducesDistinctSyntheticIvsAndCiphertexts() throws Exception {
        byte[] aad = "shared-aad".getBytes(StandardCharsets.UTF_8);

        AesGcmSivCiphertext sealedA = AesGcmSivLite.encrypt(
                KEY_256, NONCE, "message-alpha".getBytes(StandardCharsets.UTF_8), aad);
        AesGcmSivCiphertext sealedB = AesGcmSivLite.encrypt(
                KEY_256, NONCE, "message-bravo".getBytes(StandardCharsets.UTF_8), aad);

        assertFalse(Arrays.equals(sealedA.syntheticIv(), sealedB.syntheticIv()));
        assertFalse(Arrays.equals(sealedA.ciphertextWithTag(), sealedB.ciphertextWithTag()));
        assertEquals("message-alpha", new String(AesGcmSivLite.decrypt(KEY_256, NONCE, sealedA, aad), StandardCharsets.UTF_8));
        assertEquals("message-bravo", new String(AesGcmSivLite.decrypt(KEY_256, NONCE, sealedB, aad), StandardCharsets.UTF_8));
    }

    @Test
    void tamperedCiphertextAadNonceOrSyntheticIvFailsAuthentication() throws Exception {
        byte[] plaintext = "sensitive-secret".getBytes(StandardCharsets.UTF_8);
        byte[] aad = "header-v1".getBytes(StandardCharsets.UTF_8);
        AesGcmSivCiphertext sealed = AesGcmSivLite.encrypt(KEY_256, NONCE, plaintext, aad);

        // Tamper ciphertext byte
        byte[] badCt = sealed.ciphertextWithTag();
        badCt[0] ^= 0x01;
        assertThrows(AEADBadTagException.class,
                () -> AesGcmSivLite.decrypt(KEY_256, NONCE, new AesGcmSivCiphertext(sealed.syntheticIv(), badCt), aad));

        // Tamper synthetic IV
        byte[] badSiv = sealed.syntheticIv();
        badSiv[0] ^= (byte) 0x80;
        assertThrows(AEADBadTagException.class,
                () -> AesGcmSivLite.decrypt(KEY_256, NONCE, new AesGcmSivCiphertext(badSiv, sealed.ciphertextWithTag()), aad));

        // Wrong AAD
        assertThrows(AEADBadTagException.class,
                () -> AesGcmSivLite.decrypt(KEY_256, NONCE, sealed, "header-v2".getBytes(StandardCharsets.UTF_8)));

        // Wrong nonce
        assertThrows(AEADBadTagException.class,
                () -> AesGcmSivLite.decrypt(KEY_256, "other-nonce!".getBytes(StandardCharsets.US_ASCII), sealed, aad));
    }

    @Test
    void base64AndByteSerializationRoundTripIncludingEmptyPlaintext() throws Exception {
        byte[] aad = "empty-test".getBytes(StandardCharsets.UTF_8);
        String b64 = AesGcmSivLite.encryptToBase64(KEY_256, NONCE, new byte[0], aad);
        assertArrayEquals(new byte[0], AesGcmSivLite.decryptFromBase64(KEY_256, NONCE, b64, aad));

        byte[] raw = AesGcmSivLite.encryptToBytes(KEY_256, NONCE, "hello".getBytes(StandardCharsets.UTF_8), aad);
        assertArrayEquals("hello".getBytes(StandardCharsets.UTF_8),
                AesGcmSivLite.decryptFromBytes(KEY_256, NONCE, raw, aad));
    }

    @Test
    void rejectsInvalidKeyLengthAndNullInputs() {
        assertThrows(IllegalArgumentException.class,
                () -> AesGcmSivLite.encrypt(new byte[24], NONCE, new byte[4], null));
        assertThrows(IllegalArgumentException.class,
                () -> AesGcmSivLite.encrypt(KEY_256, new byte[0], new byte[4], null));
        assertThrows(IllegalArgumentException.class,
                () -> AesGcmSivLite.encrypt(KEY_256, NONCE, null, null));
        assertThrows(IllegalArgumentException.class,
                () -> AesGcmSivCiphertext.fromBytes(new byte[20]));
    }
}
