package com.msp.conc.wsdeque;

import org.junit.jupiter.api.Test;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;

class WorkStealingDequeLiteTest {

    @Test
    void ownerPopsLifoAndThiefStealsFifo() {
        var deque = new WorkStealingDequeLite<String>(8);
        assertTrue(deque.pushBottom("t1"));
        assertTrue(deque.pushBottom("t2"));
        assertTrue(deque.pushBottom("t3"));
        assertEquals(3, deque.size());

        assertEquals(Optional.of("t1"), deque.stealTop());
        assertEquals(Optional.of("t3"), deque.popBottom());
        assertEquals(Optional.of("t2"), deque.popBottom());
        assertEquals(Optional.empty(), deque.popBottom());
    }

    @Test
    void returnsFalseWhenFull() {
        var deque = new WorkStealingDequeLite<Integer>(2);
        assertTrue(deque.pushBottom(1));
        assertTrue(deque.pushBottom(2));
        assertFalse(deque.pushBottom(3));
    }

    @Test
    void rejectsNonPowerOfTwoCapacity() {
        assertThrows(IllegalArgumentException.class, () -> new WorkStealingDequeLite<>(3));
    }
}
