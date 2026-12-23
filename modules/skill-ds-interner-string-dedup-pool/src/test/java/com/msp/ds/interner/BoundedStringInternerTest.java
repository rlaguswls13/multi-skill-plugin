package com.msp.ds.interner;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;

class BoundedStringInternerTest {

    @Test
    void returnsSameCanonicalInstanceForDuplicates() {
        var interner = new BoundedStringInterner(10);
        String a = new String("tenant-alpha");
        String b = new String("tenant-alpha");
        assertSame(interner.intern(a), interner.intern(b));
        assertEquals(1L, interner.hits());
        assertEquals(1L, interner.misses());
    }

    @Test
    void evictsLeastRecentlyUsedWhenOverCapacity() {
        var interner = new BoundedStringInterner(2);
        interner.intern("a");
        interner.intern("b");
        interner.intern("a"); // refresh a
        interner.intern("c"); // evicts b
        assertEquals(2, interner.size());
    }

    @Test
    void rejectsNonPositiveCapacity() {
        assertThrows(IllegalArgumentException.class, () -> new BoundedStringInterner(0));
    }
}
