package com.msp.conc.wheeltimer;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class HashedWheelTimerLiteTest {

    @Test
    void firesTasksAcrossMultipleWheelRounds() {
        var wheel = new HashedWheelTimerLite(10, 8);
        List<String> fired = new ArrayList<>();
        wheel.schedule(20, () -> fired.add("t20"));
        wheel.schedule(100, () -> fired.add("t100")); // 10 ticks = > 1 full round

        assertEquals(1, wheel.advanceTicks(2));
        assertEquals(List.of("t20"), fired);

        assertEquals(1, wheel.advanceTicks(8));
        assertEquals(List.of("t20", "t100"), fired);
    }

    @Test
    void cancelledTaskDoesNotFire() {
        var wheel = new HashedWheelTimerLite(10, 4);
        int[] count = {0};
        var handle = wheel.schedule(30, () -> count[0]++);
        handle.cancel();
        assertTrue(handle.isCancelled());
        assertEquals(0, wheel.advanceTicks(5));
        assertEquals(0, count[0]);
    }

    @Test
    void rejectsInvalidConfig() {
        assertThrows(IllegalArgumentException.class, () -> new HashedWheelTimerLite(0, 8));
    }
}
