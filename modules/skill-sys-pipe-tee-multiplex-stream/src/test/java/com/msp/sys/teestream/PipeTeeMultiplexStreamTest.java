package com.msp.sys.teestream;

import org.junit.jupiter.api.Test;

import java.io.*;
import java.nio.charset.StandardCharsets;

import static org.junit.jupiter.api.Assertions.*;

class PipeTeeMultiplexStreamTest {

    @Test
    void fansOutWritesToMultipleSinks() throws IOException {
        var a = new ByteArrayOutputStream();
        var b = new ByteArrayOutputStream();
        try (var tee = new PipeTeeMultiplexStream(a, b)) {
            tee.write("hello".getBytes(StandardCharsets.UTF_8));
            tee.write('!');
            assertEquals(6L, tee.bytesWritten());
        }
        assertEquals("hello!", a.toString(StandardCharsets.UTF_8));
        assertEquals("hello!", b.toString(StandardCharsets.UTF_8));
    }

    @Test
    void teeCopyStreamsInputToAllSinks() throws IOException {
        var in = new ByteArrayInputStream("stream-payload".getBytes(StandardCharsets.UTF_8));
        var s1 = new ByteArrayOutputStream();
        var s2 = new ByteArrayOutputStream();
        long n = PipeTeeMultiplexStream.teeCopy(in, s1, s2);
        assertEquals(14L, n);
        assertArrayEquals(s1.toByteArray(), s2.toByteArray());
    }

    @Test
    void rejectsEmptySinkList() {
        assertThrows(IllegalArgumentException.class, PipeTeeMultiplexStream::new);
    }
}
