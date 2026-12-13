package com.msp.bin.basefast;

import org.junit.jupiter.api.Test;

import java.math.BigInteger;
import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.Random;

import static org.junit.jupiter.api.Assertions.*;

class Base36Base64UrlCodecTest {

    @Test
    void base64UrlMatchesJdkWithoutPaddingAcrossLengths() {
        Base64.Encoder jdkEnc = Base64.getUrlEncoder().withoutPadding();
        Random rng = new Random(20260417L);

        assertEquals("", Base36Base64UrlCodec.encodeBase64Url(new byte[0]));
        assertArrayEquals(new byte[0], Base36Base64UrlCodec.decodeBase64Url(""));

        // Verify RFC 4648 vectors and URL-safe characters (- and _)
        byte[] urlChars = new byte[]{(byte) 0xFB, (byte) 0xFF, (byte) 0xBF};
        String encodedSpecial = Base36Base64UrlCodec.encodeBase64Url(urlChars);
        assertEquals("-_-_", encodedSpecial);
        assertArrayEquals(urlChars, Base36Base64UrlCodec.decodeBase64Url(encodedSpecial));

        for (int len = 1; len <= 64; len++) {
            byte[] input = new byte[len];
            rng.nextBytes(input);
            String expected = jdkEnc.encodeToString(input);
            String actual = Base36Base64UrlCodec.encodeBase64Url(input);
            assertEquals(expected, actual);
            assertFalse(actual.contains("="));
            assertArrayEquals(input, Base36Base64UrlCodec.decodeBase64Url(actual));
        }
    }

    @Test
    void base64UrlLongRoundTripAndBoundaries() {
        long[] values = {0L, 1L, -1L, Long.MIN_VALUE, Long.MAX_VALUE, 0x0123_4567_89AB_CDEFL};
        for (long v : values) {
            String encoded = Base36Base64UrlCodec.encodeBase64UrlLong(v);
            assertEquals(11, encoded.length());
            assertEquals(v, Base36Base64UrlCodec.decodeBase64UrlLong(encoded));
        }
    }

    @Test
    void base36LongAndBigIntegerRoundTrip() {
        long[] longs = {0L, 1L, 35L, 36L, -1L, 123_456_789L, Long.MAX_VALUE, Long.MIN_VALUE};
        for (long v : longs) {
            String enc = Base36Base64UrlCodec.encodeBase36(v);
            assertEquals(v, Base36Base64UrlCodec.decodeBase36Long(enc));
            assertEquals(v, Base36Base64UrlCodec.decodeBase36Long(enc.toUpperCase()));
        }

        BigInteger huge = new BigInteger("1234567890123456789012345678901234567890");
        assertEquals(huge, Base36Base64UrlCodec.decodeBase36BigInteger(Base36Base64UrlCodec.encodeBase36(huge)));
        assertEquals(huge.negate(), Base36Base64UrlCodec.decodeBase36BigInteger(Base36Base64UrlCodec.encodeBase36(huge.negate())));
        assertEquals(BigInteger.ZERO, Base36Base64UrlCodec.decodeBase36BigInteger(Base36Base64UrlCodec.encodeBase36(BigInteger.ZERO)));
    }

    @Test
    void base36BytesPreservesLeadingZerosAndRoundTripsArbitraryData() {
        assertEquals("", Base36Base64UrlCodec.encodeBase36(new byte[0]));
        assertArrayEquals(new byte[0], Base36Base64UrlCodec.decodeBase36Bytes(""));

        byte[][] edgeCases = {
                new byte[]{0},
                new byte[]{0, 0, 0},
                new byte[]{0, 1},
                new byte[]{0, 0, (byte) 0xFF, 0x00, 0x01},
                new byte[]{1},
                new byte[]{(byte) 0xFF, (byte) 0xFF, (byte) 0xFF, (byte) 0xFF},
                "multi-skill-plugin-2026".getBytes(StandardCharsets.UTF_8)
        };
        for (byte[] input : edgeCases) {
            String enc = Base36Base64UrlCodec.encodeBase36(input);
            assertArrayEquals(input, Base36Base64UrlCodec.decodeBase36Bytes(enc));
            assertArrayEquals(input, Base36Base64UrlCodec.decodeBase36Bytes(enc.toUpperCase()));
        }
        assertEquals("000", Base36Base64UrlCodec.encodeBase36(new byte[]{0, 0, 0}));
        assertEquals("01", Base36Base64UrlCodec.encodeBase36(new byte[]{0, 1}));

        Random rng = new Random(987654321L);
        for (int len = 1; len <= 48; len++) {
            byte[] buf = new byte[len];
            rng.nextBytes(buf);
            assertArrayEquals(buf, Base36Base64UrlCodec.decodeBase36Bytes(Base36Base64UrlCodec.encodeBase36(buf)));
        }
    }

    @Test
    void invalidInputsThrowIllegalArgumentException() {
        // Padding '=' rejected
        assertThrows(IllegalArgumentException.class, () -> Base36Base64UrlCodec.decodeBase64Url("AA=="));
        // Standard Base64 '+' '/' rejected
        assertThrows(IllegalArgumentException.class, () -> Base36Base64UrlCodec.decodeBase64Url("AB+C"));
        assertThrows(IllegalArgumentException.class, () -> Base36Base64UrlCodec.decodeBase64Url("AB/C"));
        // Invalid length % 4 == 1
        assertThrows(IllegalArgumentException.class, () -> Base36Base64UrlCodec.decodeBase64Url("A"));
        assertThrows(IllegalArgumentException.class, () -> Base36Base64UrlCodec.decodeBase64Url("ABCDE"));
        // Non-canonical trailing bits (rem == 2, low 4 bits non-zero)
        assertThrows(IllegalArgumentException.class, () -> Base36Base64UrlCodec.decodeBase64Url("AB"));
        // Wrong length for long
        assertThrows(IllegalArgumentException.class, () -> Base36Base64UrlCodec.decodeBase64UrlLong("AAAA"));

        // Invalid Base36 characters
        assertThrows(IllegalArgumentException.class, () -> Base36Base64UrlCodec.decodeBase36Bytes("abc-123"));
        assertThrows(IllegalArgumentException.class, () -> Base36Base64UrlCodec.decodeBase36Long(""));
        assertThrows(IllegalArgumentException.class, () -> Base36Base64UrlCodec.decodeBase36BigInteger(""));
    }
}
