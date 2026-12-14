package com.msp.conc.quorum;

import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class ScatterGatherQuorumRunnerTest {

    @Test
    void returnsImmediatelyOnceQuorumIsMet() {
        var res = ScatterGatherQuorumRunner.run(List.of(
                () -> "n1",
                () -> "n2",
                () -> { Thread.sleep(3000); return "n3-slow"; }
        ), 2, Duration.ofSeconds(2));

        assertTrue(res.quorumMet());
        assertEquals(2, res.successes().size());
    }

    @Test
    void toleratesPartialFailuresWhenQuorumStillReachable() {
        var res = ScatterGatherQuorumRunner.run(List.of(
                () -> { throw new RuntimeException("down"); },
                () -> "ok1",
                () -> "ok2"
        ), 2, Duration.ofSeconds(2));

        assertTrue(res.quorumMet());
        assertEquals(2, res.successes().size());
    }

    @Test
    void failsFastWhenRemainingTasksCannotMeetQuorum() {
        var res = ScatterGatherQuorumRunner.run(List.of(
                () -> { throw new RuntimeException("f1"); },
                () -> { throw new RuntimeException("f2"); },
                () -> { Thread.sleep(3000); return "slow"; }
        ), 2, Duration.ofSeconds(2));

        assertFalse(res.quorumMet());
        assertEquals(2, res.failures().size());
    }

    @Test
    void failsWhenTimeoutExpiresBeforeQuorum() {
        var res = ScatterGatherQuorumRunner.run(List.of(
                () -> { Thread.sleep(500); return "a"; },
                () -> { Thread.sleep(500); return "b"; }
        ), 2, Duration.ofMillis(30));

        assertFalse(res.quorumMet());
    }

    @Test
    void validatesQuorumBounds() {
        assertThrows(IllegalArgumentException.class, () ->
                ScatterGatherQuorumRunner.run(List.of(() -> 1), 0, Duration.ofSeconds(1)));
        assertThrows(IllegalArgumentException.class, () ->
                ScatterGatherQuorumRunner.run(List.of(() -> 1), 2, Duration.ofSeconds(1)));
    }
}
