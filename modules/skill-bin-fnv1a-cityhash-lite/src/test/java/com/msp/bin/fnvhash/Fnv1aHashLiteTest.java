package com.msp.bin.fnvhash;

import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;

import static org.junit.jupiter.api.Assertions.*;

class Fnv1aHashLiteTest {

    @Test
    void matchesOfficialFnv1a32And64Vectors() {
        assertEquals(0x811c9dc5, Fnv1aHashLite.fnv1a32(""));
        assertEquals(0xe40c292c, Fnv1aHashLite.fnv1a32("a"));
        assertEquals(0xbf9cf968, Fnv1aHashLite.fnv1a32("foobar"));

        assertEquals(0xcbf29ce484222325L, Fnv1aHashLite.fnv1a64(""));
        assertEquals(0xaf63dc4c8601ec8cL, Fnv1aHashLite.fnv1a64("a"));
        assertEquals(0x85944171f73967e8L, Fnv1aHashLite.fnv1a64("foobar"));
    }

    @Test
    void cityHash64LiteIsDeterministicAndAvalanches() {
        long h1 = Fnv1aHashLite.cityHash64Lite("hello-world-2026".getBytes(StandardCharsets.UTF_8));
        long h2 = Fnv1aHashLite.cityHash64Lite("hello-world-2026".getBytes(StandardCharsets.UTF_8));
        long h3 = Fnv1aHashLite.cityHash64Lite("hello-world-2027".getBytes(StandardCharsets.UTF_8));
        assertEquals(h1, h2);
        assertNotEquals(h1, h3);
    }

    @Test
    void rejectsNullInput() {
        assertThrows(NullPointerException.class, () -> Fnv1aHashLite.fnv1a32((byte[]) null));
        assertThrows(NullPointerException.class, () -> Fnv1aHashLite.cityHash64Lite(null));
    }
}
