package com.msp.bin.uuxx;

import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;
import java.util.Random;

import static org.junit.jupiter.api.Assertions.*;

class UuXxCodecTest {

    @Test
    void uuEncodeClassicCatVectorAndRoundTrip() {
        // Classic Wikipedia UUEncode example: "Cat" -> length 3 ('#'), encoded "0V%T"
        byte[] cat = "Cat".getBytes(StandardCharsets.US_ASCII);
        String uu = UuXxCodec.encodeUu(cat, "cat.txt", "644");
        assertEquals("begin 644 cat.txt\n#0V%T\n`\nend\n", uu);

        UuXxCodec.DecodedFile decoded = UuXxCodec.decodeUu(uu);
        assertEquals("cat.txt", decoded.filename());
        assertEquals("644", decoded.mode());
        assertArrayEquals(cat, decoded.data());

        // Legacy space-zero framing with CRLF line endings must also decode cleanly
        String legacyCrlf = "begin 600 cat.txt\r\n#0V%T\r\n \r\nend\r\n";
        UuXxCodec.DecodedFile legacyDecoded = UuXxCodec.decodeUu(legacyCrlf);
        assertEquals("600", legacyDecoded.mode());
        assertArrayEquals(cat, legacyDecoded.data());
    }

    @Test
    void xxEncodeFramingAndRoundTrip() {
        byte[] payload = "Hello, XXEncode 2026!".getBytes(StandardCharsets.UTF_8);
        String xx = UuXxCodec.encodeXx(payload, "hello.bin", "755");
        assertTrue(xx.startsWith("begin 755 hello.bin\n"));
        assertTrue(xx.endsWith("\n+\nend\n"));

        UuXxCodec.DecodedFile decoded = UuXxCodec.decodeXx(xx);
        assertEquals("hello.bin", decoded.filename());
        assertEquals("755", decoded.mode());
        assertArrayEquals(payload, decoded.data());
    }

    @Test
    void multiLineBinaryPayloadsAcrossExactAndPartial45ByteBoundaries() {
        Random rng = new Random(20260417L);
        for (int len : new int[]{0, 1, 2, 3, 44, 45, 46, 90, 91, 512}) {
            byte[] data = new byte[len];
            rng.nextBytes(data);

            String uu = UuXxCodec.encodeUu(data, "blob.dat");
            assertArrayEquals(data, UuXxCodec.decodeUuBytes(uu));

            String xx = UuXxCodec.encodeXx(data, "blob.dat");
            assertArrayEquals(data, UuXxCodec.decodeXxBytes(xx));
        }
    }

    @Test
    void allZeroAndAll0xFFPayloadsRoundTrip() {
        byte[] zeros = new byte[100];
        byte[] ones = new byte[100];
        java.util.Arrays.fill(ones, (byte) 0xFF);

        assertArrayEquals(zeros, UuXxCodec.decodeUuBytes(UuXxCodec.encodeUu(zeros, "zeros.bin")));
        assertArrayEquals(ones, UuXxCodec.decodeUuBytes(UuXxCodec.encodeUu(ones, "ones.bin")));
        assertArrayEquals(zeros, UuXxCodec.decodeXxBytes(UuXxCodec.encodeXx(zeros, "zeros.bin")));
        assertArrayEquals(ones, UuXxCodec.decodeXxBytes(UuXxCodec.encodeXx(ones, "ones.bin")));
    }

    @Test
    void malformedFramesAndInvalidCharactersThrowIllegalArgumentException() {
        assertThrows(IllegalArgumentException.class, () -> UuXxCodec.decodeUu("not-a-header\nend\n"));
        assertThrows(IllegalArgumentException.class, () -> UuXxCodec.decodeUu("begin 644 a.txt\n#0V%T\n`")); // missing end
        assertThrows(IllegalArgumentException.class, () -> UuXxCodec.decodeUu("begin 644 a.txt\n#0V\n`\nend\n")); // truncated
        assertThrows(IllegalArgumentException.class, () -> UuXxCodec.decodeXx("begin 644 a.txt\n#$$$\n+\nend\n")); // invalid XX char
        assertThrows(IllegalArgumentException.class, () -> UuXxCodec.encodeUu(new byte[1], "bad\nname"));
        assertThrows(IllegalArgumentException.class, () -> UuXxCodec.encodeXx(new byte[1], "a.txt", "64 4"));
    }
}
