package com.msp.conc.phaserpipe;

import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

import static org.junit.jupiter.api.Assertions.*;

class PhaserStagePipelineTest {

    @Test
    void executesAllStagesWithBarrierOrdering() {
        List<String> events = new CopyOnWriteArrayList<>();
        var pipeline = new PhaserStagePipeline<Integer>()
                .addStage(x -> { events.add("S1:" + x); return x * 2; })
                .addStage(x -> { events.add("S2:" + x); return x + 1; });

        List<Integer> out = pipeline.executeAll(List.of(1, 2, 3));
        assertEquals(List.of(3, 5, 7), out);
        // All 3 items must finish S1 before any item enters S2
        for (int i = 0; i < 3; i++) assertTrue(events.get(i).startsWith("S1:"));
        for (int i = 3; i < 6; i++) assertTrue(events.get(i).startsWith("S2:"));
    }

    @Test
    void handlesEmptyInput() {
        var pipeline = new PhaserStagePipeline<String>().addStage(String::toUpperCase);
        assertTrue(pipeline.executeAll(List.of()).isEmpty());
    }

    @Test
    void returnsCopyWhenNoStagesConfigured() {
        var pipeline = new PhaserStagePipeline<Integer>();
        assertEquals(List.of(10, 20), pipeline.executeAll(List.of(10, 20)));
    }
}
