package com.msp.graph.intervalsched;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class WeightedIntervalSchedulerTest {

    @Test
    void selectsMaximumWeightNonOverlappingJobs() {
        var jobs = List.of(
                new WeightedIntervalScheduler.Job("j1", 1, 3, 50),
                new WeightedIntervalScheduler.Job("j2", 2, 5, 20),
                new WeightedIntervalScheduler.Job("j3", 4, 6, 100),
                new WeightedIntervalScheduler.Job("j4", 6, 8, 60)
        );
        var res = WeightedIntervalScheduler.optimize(jobs);
        assertEquals(210.0, res.totalWeight(), 1e-9); // j1 + j3 + j4
        assertEquals(3, res.selectedJobs().size());
    }

    @Test
    void handlesEmptyInput() {
        assertEquals(0.0, WeightedIntervalScheduler.optimize(List.of()).totalWeight(), 1e-9);
    }

    @Test
    void rejectsReversedJobBounds() {
        assertThrows(IllegalArgumentException.class, () -> new WeightedIntervalScheduler.Job("bad", 5, 2, 10));
    }
}
