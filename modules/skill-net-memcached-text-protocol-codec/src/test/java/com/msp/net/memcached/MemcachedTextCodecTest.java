package com.msp.net.memcached;

import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;

import static org.junit.jupiter.api.Assertions.*;

class MemcachedTextCodecTest {

    @Test
    void encodesSetGetAndDeleteCommands() {
        String setWire = new String(MemcachedTextCodec.encodeSet("user:1", 0, 60, "kim".getBytes()), StandardCharsets.US_ASCII);
        assertEquals("set user:1 0 60 3\r\nkim\r\n", setWire);
        assertEquals("get k1 k2\r\n", new String(MemcachedTextCodec.encodeGet("k1", "k2"), StandardCharsets.US_ASCII));
        assertEquals("delete k1\r\n", new String(MemcachedTextCodec.encodeDelete("k1"), StandardCharsets.US_ASCII));
    }

    @Test
    void parsesMultiValueGetResponseWithCas() {
        byte[] resp = "VALUE k1 0 5 99\r\nhello\r\nVALUE k2 2 3\r\nbye\r\nEND\r\n".getBytes(StandardCharsets.US_ASCII);
        var items = MemcachedTextCodec.parseGetResponse(resp);
        assertEquals(2, items.size());
        assertEquals("k1", items.get(0).key());
        assertEquals(99L, items.get(0).casUnique());
        assertEquals("hello", new String(items.get(0).data(), StandardCharsets.UTF_8));
        assertNull(items.get(1).casUnique());
    }

    @Test
    void rejectsWhitespaceInKey() {
        assertThrows(IllegalArgumentException.class, () -> MemcachedTextCodec.encodeGet("bad key"));
    }
}
