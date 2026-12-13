package com.msp.bin.base85;

import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;
import java.util.Random;

import static org.junit.jupiter.api.Assertions.*;

class Base85CodecTest {

    @Test
    void adobeAscii85KnownVectorsAndZeroCompression() {
        // Zero block compression ('z')
        byte[] zeros8 = new byte[8];
        assertEquals("zz", Base85Codec.encodeAscii85(zeros8));
        assertEquals("<~zz~>", Base85Codec.encodeAscii85Framed(zeros8));
        assertArrayEquals(zeros8, Base85Codec.decodeAscii85("<~ z \n z ~>"));

        // Classic Wikipedia / Adobe Ascii85 vector: "Man " -> "9jqo^"
        byte[] man = "Man ".getBytes(StandardCharsets.US_ASCII);
        assertEquals("9jqo^", Base85Codec.encodeAscii85(man));
        assertArrayEquals(man, Base85Codec.decodeAscii85("<~9jqo^~>"));

        // Partial block lengths 1, 2, 3
        for (String s : new String[]{"A", "AB", "ABC", "ABCD", "Hello, Ascii85!"}) {
            byte[] raw = s.getBytes(StandardCharsets.UTF_8);
            String framed = Base85Codec.encodeAscii85Framed(raw);
            assertTrue(framed.startsWith("<~") && framed.endsWith("~>"));
            assertArrayEquals(raw, Base85Codec.decodeAscii85(framed));
        }
    }

    @Test
    void zeroMqZ85OfficialReferenceVectorAndRoundTrip() {
        // Official ZeroMQ RFC 32 vector: 0x86 0x4F 0xD2 0x6F 0xB5 0x59 0xF7 0x5B -> "HelloWorld"
        byte[] rfc32Bytes = new byte[]{
                (byte) 0x86, 0x4F, (byte) 0xD2, 0x6F,
                (byte) 0xB5, 0x59, (byte) 0xF7, 0x5B
        };
        assertEquals("HelloWorld", Base85Codec.encodeZ85(rfc32Bytes));
        assertArrayEquals(rfc32Bytes, Base85Codec.decodeZ85("HelloWorld"));

        Random rng = new Random(2026L);
        for (int len : new int[]{0, 4, 8, 16, 64}) {
            byte[] data = new byte[len];
            rng.nextBytes(data);
            String enc = Base85Codec.encodeZ85(data);
            assertEquals((len / 4) * 5, enc.length());
            assertArrayEquals(data, Base85Codec.decodeZ85(enc));
        }
    }

    @Test
    void rfc1924Base85ReferenceAndArbitraryLengthRoundTrip() {
        assertEquals("", Base85Codec.encodeRfc1924(new byte[0]));
        assertArrayEquals(new byte[0], Base85Codec.decodeRfc1924(""));

        // "Hello, world!" (13 bytes) in Python base64.b85encode -> "NM&qnZ!92pZ*pv8Ap"
        byte[] hello = "Hello, world!".getBytes(StandardCharsets.US_ASCII);
        String encoded = Base85Codec.encodeRfc1924(hello);
        assertEquals("NM&qnZ!92pZ*pv8Ap", encoded);
        assertArrayEquals(hello, Base85Codec.decodeRfc1924(encoded));

        Random rng = new Random(1924L);
        for (int len = 1; len <= 50; len++) {
            byte[] data = new byte[len];
            rng.nextBytes(data);
            assertArrayEquals(data, Base85Codec.decodeRfc1924(Base85Codec.encodeRfc1924(data)));
        }
    }

    @Test
    void allMaxBytes0xFFRoundTripAcrossAllThreeVariants() {
        byte[] allFF = new byte[]{(byte) 0xFF, (byte) 0xFF, (byte) 0xFF, (byte) 0xFF};
        assertArrayEquals(allFF, Base85Codec.decodeAscii85(Base85Codec.encodeAscii85(allFF)));
        assertArrayEquals(allFF, Base85Codec.decodeZ85(Base85Codec.encodeZ85(allFF)));
        assertArrayEquals(allFF, Base85Codec.decodeRfc1924(Base85Codec.encodeRfc1924(allFF)));
    }

    @Test
    void invalidInputsAndOverflowsThrowIllegalArgumentException() {
        // Ascii85 errors
        assertThrows(IllegalArgumentException.class, () -> Base85Codec.decodeAscii85("<~abc"));
        assertThrows(IllegalArgumentException.class, () -> Base85Codec.decodeAscii85("az")); // 'z' inside group
        assertThrows(IllegalArgumentException.class, () -> Base85Codec.decodeAscii85("!")); // 1-char dangling
        assertThrows(IllegalArgumentException.class, () -> Base85Codec.decodeAscii85("uuuuu")); // > 0xFFFFFFFF
        assertThrows(IllegalArgumentException.class, () -> Base85Codec.decodeAscii85("v")); // > 'u'

        // Z85 errors
        assertThrows(IllegalArgumentException.class, () -> Base85Codec.encodeZ85(new byte[]{1, 2, 3}));
        assertThrows(IllegalArgumentException.class, () -> Base85Codec.decodeZ85("Hello!"));
        assertThrows(IllegalArgumentException.class, () -> Base85Codec.decodeZ85("#####")); // > 0xFFFFFFFF
        assertThrows(IllegalArgumentException.class, () -> Base85Codec.decodeZ85("Hell\"")); // invalid char

        // RFC 1924 errors
        assertThrows(IllegalArgumentException.class, () -> Base85Codec.decodeRfc1924("A"));
        assertThrows(IllegalArgumentException.class, () -> Base85Codec.decodeRfc1924("~~~~~")); // > 0xFFFFFFFF
        assertThrows(IllegalArgumentException.class, () -> Base85Codec.decodeRfc1924("AB'CD")); // invalid char
    }
}
