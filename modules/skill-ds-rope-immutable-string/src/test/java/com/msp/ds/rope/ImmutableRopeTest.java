package com.msp.ds.rope;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class ImmutableRopeTest {

    @Test
    void supportsImmutableConcatInsertDeleteAndCharAt() {
        var r1 = ImmutableRope.of("Hello World");
        var r2 = r1.insert(5, " Java");
        assertEquals("Hello World", r1.toString());
        assertEquals("Hello Java World", r2.toString());
        assertEquals('J', r2.charAt(6));

        var r3 = r2.delete(5, 10);
        assertEquals("Hello World", r3.toString());
    }

    @Test
    void splitsAccuratelyAcrossConcatenatedNodes() {
        var rope = ImmutableRope.of("abc").concat(ImmutableRope.of("def")).concat(ImmutableRope.of("ghi"));
        var parts = rope.split(4);
        assertEquals("abcd", parts[0].toString());
        assertEquals("efghi", parts[1].toString());
    }

    @Test
    void rejectsOutOfBoundsAccess() {
        var rope = ImmutableRope.of("hi");
        assertThrows(IndexOutOfBoundsException.class, () -> rope.charAt(5));
        assertThrows(IndexOutOfBoundsException.class, () -> rope.split(5));
    }
}
