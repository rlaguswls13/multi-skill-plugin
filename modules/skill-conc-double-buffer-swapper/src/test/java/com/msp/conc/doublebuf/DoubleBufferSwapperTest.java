package com.msp.conc.doublebuf;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class DoubleBufferSwapperTest {

    @Test
    void swapsFrontAndBackBuffersAtomically() {
        var swapper = new DoubleBufferSwapper<>(new ArrayList<>(List.of("v1")), new ArrayList<String>());
        assertEquals(List.of("v1"), swapper.front());

        swapper.writeBackAndSwap(back -> {
            back.clear();
            back.add("v2");
        });
        assertEquals(List.of("v2"), swapper.front());
        assertEquals(List.of("v1"), swapper.back());
        assertEquals(1L, swapper.swapCount());
    }

    @Test
    void allowsDirectManualSwap() {
        var swapper = new DoubleBufferSwapper<>("A", "B");
        assertEquals("A", swapper.front());
        assertEquals("B", swapper.swap());
        assertEquals("A", swapper.swap());
        assertEquals(2L, swapper.swapCount());
    }

    @Test
    void rejectsNullInitialBuffers() {
        assertThrows(NullPointerException.class, () -> new DoubleBufferSwapper<>(null, "B"));
        assertThrows(NullPointerException.class, () -> new DoubleBufferSwapper<>("A", null));
    }
}
