package com.msp.bin.netstring;

import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class NetstringCodecTest {

    @Test
    void roundTripsSingleAndMultipleNetstrings() {
        byte[] wire = NetstringCodec.encodeAll(List.of(
                "hello world!".getBytes(StandardCharsets.UTF_8),
                new byte[0],
                "abc".getBytes(StandardCharsets.UTF_8)));
        assertEquals("12:hello world!,0:,3:abc,", new String(wire, StandardCharsets.UTF_8));
        var decoded = NetstringCodec.decodeAll(wire);
        assertEquals(3, decoded.size());
        assertEquals("hello world!", new String(decoded.get(0), StandardCharsets.UTF_8));
        assertEquals(0, decoded.get(1).length);
        assertEquals("abc", new String(decoded.get(2), StandardCharsets.UTF_8));
    }

    @Test
    void rejectsMissingCommaOrColon() {
        assertThrows(IllegalArgumentException.class, () -> NetstringCodec.decodeAll("3:abc;".getBytes()));
        assertThrows(IllegalArgumentException.class, () -> NetstringCodec.decodeAll("abc".getBytes()));
    }

    @Test
    void handlesEmptyInput() {
        assertTrue(NetstringCodec.decodeAll(new byte[0]).isEmpty());
    }
}
