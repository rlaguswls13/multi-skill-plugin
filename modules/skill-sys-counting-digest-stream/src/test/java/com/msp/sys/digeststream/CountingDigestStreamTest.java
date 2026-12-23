package com.msp.sys.digeststream;

import org.junit.jupiter.api.Test;

import java.io.*;
import java.nio.charset.StandardCharsets;

import static org.junit.jupiter.api.Assertions.*;

class CountingDigestStreamTest {

    @Test
    void countsBytesAndComputesKnownSha256() throws IOException {
        var out = new ByteArrayOutputStream();
        var sum = CountingDigestStream.copyAndDigest(
                new ByteArrayInputStream("abc".getBytes(StandardCharsets.UTF_8)), out, "SHA-256");
        assertEquals(3L, sum.byteCount());
        assertEquals("ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad", sum.hexDigest());
        assertEquals("abc", out.toString(StandardCharsets.UTF_8));
    }

    @Test
    void streamsThroughOutputWrapper() throws IOException {
        var sink = new ByteArrayOutputStream();
        var wrapper = new CountingDigestStream.CountingDigestOutputStream(sink, "SHA-256");
        wrapper.write("abc".getBytes(StandardCharsets.UTF_8));
        var res = wrapper.finish();
        assertEquals(3L, res.byteCount());
        assertEquals("ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad", res.hexDigest());
    }

    @Test
    void rejectsUnknownAlgorithm() {
        assertThrows(IllegalArgumentException.class,
                () -> CountingDigestStream.digestOnly(new ByteArrayInputStream(new byte[0]), "NO-SUCH-ALG"));
    }
}
