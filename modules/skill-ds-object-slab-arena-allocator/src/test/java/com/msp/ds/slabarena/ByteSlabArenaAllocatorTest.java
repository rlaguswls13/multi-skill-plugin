package com.msp.ds.slabarena;

import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class ByteSlabArenaAllocatorTest {

    @Test
    void allocatesSequentialSlicesAndTracksUsage() {
        var arena = new ByteSlabArenaAllocator(16);
        var s1 = arena.copyOf("abc".getBytes(StandardCharsets.UTF_8));
        var s2 = arena.allocate(5);
        assertEquals(0, s1.offset());
        assertEquals(3, s2.offset());
        assertEquals(8, arena.usedBytes());
        assertEquals(8, arena.remainingBytes());
    }

    @Test
    void resetReclaimsEntireSlab() {
        var arena = new ByteSlabArenaAllocator(8);
        arena.allocate(8);
        assertThrows(IllegalStateException.class, () -> arena.allocate(1));
        arena.reset();
        assertEquals(0, arena.usedBytes());
        assertEquals(8, arena.allocate(8).length());
    }

    @Test
    void rejectsNonPositiveCapacity() {
        assertThrows(IllegalArgumentException.class, () -> new ByteSlabArenaAllocator(0));
    }
}
