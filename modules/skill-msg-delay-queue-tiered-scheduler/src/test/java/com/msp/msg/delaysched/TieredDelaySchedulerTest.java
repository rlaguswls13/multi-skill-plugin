package com.msp.msg.delaysched;

import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.time.Instant;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class TieredDelaySchedulerTest {

    @Test
    void drainsMessagesInTierChronologicalOrder() {
        var sched = new TieredDelayScheduler<String>(List.of(Duration.ofSeconds(5), Duration.ofSeconds(30)));
        Instant t0 = Instant.parse("2026-12-15T00:00:00Z");

        sched.scheduleTier("m2", "later", 1, t0);
        sched.scheduleTier("m1", "sooner", 0, t0);

        assertTrue(sched.drainDue(t0.plusSeconds(4)).isEmpty());
        var due1 = sched.drainDue(t0.plusSeconds(5));
        assertEquals(1, due1.size());
        assertEquals("m1", due1.get(0).id());

        var due2 = sched.drainDue(t0.plusSeconds(35));
        assertEquals(1, due2.size());
        assertEquals("m2", due2.get(0).id());
        assertEquals(0, sched.pendingCount());
    }

    @Test
    void clampsOutOfRangeTierLevel() {
        var sched = new TieredDelayScheduler<String>(List.of(Duration.ofSeconds(10)));
        Instant t0 = Instant.parse("2026-12-15T00:00:00Z");
        var m = sched.scheduleTier("m", "x", 99, t0);
        assertEquals(0, m.tierLevel());
    }

    @Test
    void rejectsEmptyTiers() {
        assertThrows(IllegalArgumentException.class, () -> new TieredDelayScheduler<>(List.of()));
    }
}
