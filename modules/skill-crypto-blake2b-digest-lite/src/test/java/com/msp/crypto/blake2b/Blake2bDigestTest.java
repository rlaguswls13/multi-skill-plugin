package com.msp.crypto.blake2b;

import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;
import java.util.HexFormat;

import static org.junit.jupiter.api.Assertions.*;

class Blake2bDigestTest {

    @Test
    void matchesRfc7693EmptyStringVector() {
        String expected = "786a02f742015903c6c6fd852552d272912f4740e15847618a86e217f71f5419"
                + "d25e1031afee585313896444934eb04b903a685b1448b755d56f701afe9be2ce";
        assertEquals(expected, Blake2bDigest.hash512Hex(""));
    }

    @Test
    void matchesRfc7693AbcVector() {
        String expected = "ba80a53f981c4d0d6a2797b69f12f6e94c212f14685ac4b74b12bb6fdbffa2d1"
                + "7d87c5392aab792dc252d5de4533cc9518d38aa8dbf1925ab92386edd4009923";
        assertEquals(expected, Blake2bDigest.hash512Hex("abc"));
    }

    @Test
    void streamingMultiChunkMatchesOneShotHash() {
        byte[] payload = "a".repeat(300).getBytes(StandardCharsets.UTF_8);
        byte[] oneShot = Blake2bDigest.hash256(payload);

        Blake2bDigest streaming = new Blake2bDigest(32);
        streaming.update(payload, 0, 50);
        streaming.update(payload, 50, 128);
        streaming.update(payload, 178, 122);

        assertArrayEquals(oneShot, streaming.digest());
    }

    @Test
    void supportsKeyedMacAndVariableOutputLengths() {
        byte[] msg = "authenticate-me".getBytes(StandardCharsets.UTF_8);
        byte[] key1 = "key-alpha".getBytes(StandardCharsets.UTF_8);
        byte[] key2 = "key-beta".getBytes(StandardCharsets.UTF_8);

        byte[] mac1 = Blake2bDigest.hash(msg, 32, key1);
        byte[] mac2 = Blake2bDigest.hash(msg, 32, key2);
        byte[] shortHash = Blake2bDigest.hash(msg, 16, null);

        assertEquals(32, mac1.length);
        assertEquals(16, shortHash.length);
        assertNotEquals(HexFormat.of().formatHex(mac1), HexFormat.of().formatHex(mac2));
    }

    @Test
    void rejectsOutOfRangeDigestOrKeyLength() {
        assertThrows(IllegalArgumentException.class, () -> new Blake2bDigest(0));
        assertThrows(IllegalArgumentException.class, () -> new Blake2bDigest(65));
        assertThrows(IllegalArgumentException.class, () -> new Blake2bDigest(32, new byte[65]));
    }
}
