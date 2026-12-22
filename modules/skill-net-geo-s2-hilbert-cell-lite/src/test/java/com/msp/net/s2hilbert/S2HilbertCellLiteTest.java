package com.msp.net.s2hilbert;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class S2HilbertCellLiteTest {

    @Test
    void encodesAndDecodesSeoulCoordinatesWithHierarchy() {
        var cell = S2HilbertCellLite.encode(37.5665, 126.9780, 12);
        var center = S2HilbertCellLite.decodeCenter(cell);
        assertEquals(37.5665, center.latitude(), 0.1);
        assertEquals(126.9780, center.longitude(), 0.1);

        var parent = S2HilbertCellLite.parent(cell);
        assertEquals(11, parent.level());
        assertEquals(S2HilbertCellLite.encode(37.5665, 126.9780, 11).index(), parent.index());
    }

    @Test
    void returnsEightNeighborsForInteriorCell() {
        var cell = S2HilbertCellLite.encode(37.5665, 126.9780, 10);
        var neighbors = S2HilbertCellLite.neighbors(cell);
        assertEquals(8, neighbors.size());
        assertFalse(neighbors.contains(cell));
        assertTrue(cell.toHex().startsWith("L10:"));
    }

    @Test
    void rejectsOutOfRangeLatLonOrLevel() {
        assertThrows(IllegalArgumentException.class, () -> S2HilbertCellLite.encode(95.0, 0.0, 10));
        assertThrows(IllegalArgumentException.class, () -> S2HilbertCellLite.encode(0.0, 0.0, 0));
    }
}
