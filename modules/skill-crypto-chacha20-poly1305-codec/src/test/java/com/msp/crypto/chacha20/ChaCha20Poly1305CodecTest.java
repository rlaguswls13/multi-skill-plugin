package com.msp.crypto.chacha20;

import org.junit.jupiter.api.Test;

import javax.crypto.AEADBadTagException;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.HexFormat;

import static org.junit.jupiter.api.Assertions.*;

class ChaCha20Poly1305CodecTest {

    private static final HexFormat HEX = HexFormat.of();

    @Test
    void encryptAndDecryptWithExplicitNonceAndAad() throws Exception {
        byte[] key = ChaCha20Poly1305Codec.generateKey();
        byte[] nonce = ChaCha20Poly1305Codec.generateNonce();
        byte[] plaintext = "high-throughput-stream-frame".getBytes(StandardCharsets.UTF_8);
        byte[] aad = "session-42".getBytes(StandardCharsets.UTF_8);

        byte[] sealed = ChaCha20Poly1305Codec.encrypt(key, nonce, plaintext, aad);
        assertEquals(plaintext.length + ChaCha20Poly1305Codec.TAG_SIZE_BYTES, sealed.length);
        assertArrayEquals(plaintext, ChaCha20Poly1305Codec.decrypt(key, nonce, sealed, aad));
    }

    @Test
    void base64EnvelopeRoundTripGeneratesUniqueNonces() throws Exception {
        byte[] key = ChaCha20Poly1305Codec.generateKey();
        byte[] plaintext = "token-payload-2026".getBytes(StandardCharsets.UTF_8);
        byte[] aad = "v1".getBytes(StandardCharsets.UTF_8);

        String env1 = ChaCha20Poly1305Codec.encryptToBase64(key, plaintext, aad);
        String env2 = ChaCha20Poly1305Codec.encryptToBase64(key, plaintext, aad);

        assertNotEquals(env1, env2);
        assertArrayEquals(plaintext, ChaCha20Poly1305Codec.decryptFromBase64(key, env1, aad));
        assertArrayEquals(plaintext, ChaCha20Poly1305Codec.decryptFromBase64(key, env2, aad));
    }

    @Test
    void matchesRfc8439Section282TestVector() throws Exception {
        byte[] key = HEX.parseHex("808182838485868788898a8b8c8d8e8f909192939495969798999a9b9c9d9e9f");
        byte[] nonce = HEX.parseHex("070000004041424344454647");
        byte[] aad = HEX.parseHex("50515253c0c1c2c3c4c5c6c7");
        byte[] plaintext = "Ladies and Gentlemen of the class of '99: If I could offer you only one tip for the future, sunscreen would be it."
                .getBytes(StandardCharsets.US_ASCII);

        byte[] expectedCiphertext = HEX.parseHex(
                "d31a8d34648e60db7b86afbc53ef7ec2a4aded51296e08fea9e2b5a736ee62d6"
                        + "3dbea45e8ca9671282fafb69da92728b1a71de0a9e060b2905d6a5b67ecd3b36"
                        + "92ddbd7f2d778b8c9803aee328091b58fab324e4fad675945585808b4831d7bc"
                        + "3ff4def08e4b7a9de576d26586cec64b6116");
        byte[] expectedTag = HEX.parseHex("1ae10b594f09e26a7e902ecbd0600691");

        byte[] actual = ChaCha20Poly1305Codec.encrypt(key, nonce, plaintext, aad);
        assertArrayEquals(expectedCiphertext, Arrays.copyOfRange(actual, 0, expectedCiphertext.length));
        assertArrayEquals(expectedTag, Arrays.copyOfRange(actual, expectedCiphertext.length, actual.length));
        assertArrayEquals(plaintext, ChaCha20Poly1305Codec.decrypt(key, nonce, actual, aad));
    }

    @Test
    void tamperedCiphertextTagNonceOrAadThrowsAeadBadTagException() throws Exception {
        byte[] key = ChaCha20Poly1305Codec.generateKey();
        byte[] nonce = ChaCha20Poly1305Codec.generateNonce();
        byte[] plaintext = "confidential".getBytes(StandardCharsets.UTF_8);
        byte[] aad = "header-a".getBytes(StandardCharsets.UTF_8);

        byte[] sealed = ChaCha20Poly1305Codec.encrypt(key, nonce, plaintext, aad);

        byte[] tamperedCt = Arrays.copyOf(sealed, sealed.length);
        tamperedCt[0] ^= 0x01;
        assertThrows(AEADBadTagException.class,
                () -> ChaCha20Poly1305Codec.decrypt(key, nonce, tamperedCt, aad));

        byte[] tamperedTag = Arrays.copyOf(sealed, sealed.length);
        tamperedTag[tamperedTag.length - 1] ^= 0x01;
        assertThrows(AEADBadTagException.class,
                () -> ChaCha20Poly1305Codec.decrypt(key, nonce, tamperedTag, aad));

        assertThrows(AEADBadTagException.class,
                () -> ChaCha20Poly1305Codec.decrypt(key, nonce, sealed, "header-b".getBytes(StandardCharsets.UTF_8)));

        byte[] wrongNonce = Arrays.copyOf(nonce, nonce.length);
        wrongNonce[0] ^= 0x01;
        assertThrows(AEADBadTagException.class,
                () -> ChaCha20Poly1305Codec.decrypt(key, wrongNonce, sealed, aad));
    }

    @Test
    void handlesEmptyPlaintextAndLargePayload() throws Exception {
        byte[] key = ChaCha20Poly1305Codec.generateKey();

        String emptyEnv = ChaCha20Poly1305Codec.encryptToBase64(key, new byte[0], null);
        assertArrayEquals(new byte[0], ChaCha20Poly1305Codec.decryptFromBase64(key, emptyEnv, null));

        byte[] large = new byte[64 * 1024];
        Arrays.fill(large, (byte) 0x5A);
        String largeEnv = ChaCha20Poly1305Codec.encryptToBase64(key, large, "bulk".getBytes(StandardCharsets.UTF_8));
        assertArrayEquals(large, ChaCha20Poly1305Codec.decryptFromBase64(key, largeEnv, "bulk".getBytes(StandardCharsets.UTF_8)));
    }

    @Test
    void rejectsInvalidKeySizeInvalidNonceSizeAndMalformedBase64() {
        byte[] key = ChaCha20Poly1305Codec.generateKey();
        byte[] nonce = ChaCha20Poly1305Codec.generateNonce();

        assertThrows(IllegalArgumentException.class,
                () -> ChaCha20Poly1305Codec.encrypt(new byte[16], nonce, new byte[4], null));
        assertThrows(IllegalArgumentException.class,
                () -> ChaCha20Poly1305Codec.encrypt(key, new byte[8], new byte[4], null));
        assertThrows(IllegalArgumentException.class,
                () -> ChaCha20Poly1305Codec.decrypt(key, nonce, new byte[10], null));
        assertThrows(IllegalArgumentException.class,
                () -> ChaCha20Envelope.fromBase64("   "));
        assertThrows(IllegalArgumentException.class,
                () -> ChaCha20Envelope.fromBytes(new byte[20]));
    }
}
