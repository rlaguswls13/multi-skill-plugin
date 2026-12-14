package com.msp.test.boundary;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class BoundaryValueGeneratorTest {

    @Test
    void generatesStandardSevenPointLongBoundaries() {
        List<Long> b = BoundaryValueGenerator.longBoundaries(10, 20);
        assertEquals(List.of(9L, 10L, 11L, 15L, 19L, 20L, 21L), b);
    }

    @Test
    void generatesStringLengthBoundaries() {
        List<String> s = BoundaryValueGenerator.stringLengthBoundaries(1, 3, 'a');
        assertEquals(List.of("", "a", "aa", "aaa", "aaaa"), s);
    }

    @Test
    void rejectsInvertedBounds() {
        assertThrows(IllegalArgumentException.class, () -> BoundaryValueGenerator.longBoundaries(10, 5));
        assertThrows(IllegalArgumentException.class, () -> BoundaryValueGenerator.stringLengthBoundaries(-1, 5, 'x'));
    }
}
