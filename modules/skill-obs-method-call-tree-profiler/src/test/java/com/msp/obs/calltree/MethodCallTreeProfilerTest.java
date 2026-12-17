package com.msp.obs.calltree;

import org.junit.jupiter.api.Test;

import java.util.concurrent.atomic.AtomicLong;

import static org.junit.jupiter.api.Assertions.*;

class MethodCallTreeProfilerTest {

    @Test
    void tracksNestedTotalAndSelfTimesDeterministically() {
        AtomicLong clock = new AtomicLong(0L);
        var profiler = new MethodCallTreeProfiler(clock::get);

        try (var ignored = profiler.enter("handleRequest")) {
            clock.addAndGet(100);
            try (var ignored2 = profiler.enter("dbQuery")) {
                clock.addAndGet(300);
            }
            clock.addAndGet(50);
        }

        var root = profiler.roots().get(0);
        assertEquals(450L, root.durationNanos());
        assertEquals(150L, root.selfTimeNanos());
        assertEquals(300L, root.children().get(0).durationNanos());
        assertTrue(profiler.renderTree().contains("  dbQuery total=300ns self=300ns"));
    }

    @Test
    void detectsOutOfOrderScopeClosing() {
        var profiler = new MethodCallTreeProfiler();
        var outer = profiler.enter("outer");
        var inner = profiler.enter("inner");
        assertThrows(IllegalStateException.class, outer::close);
        inner.close();
        outer.close();
    }

    @Test
    void rejectsBlankMethodName() {
        assertThrows(IllegalArgumentException.class, () -> new MethodCallTreeProfiler().enter(" "));
    }
}
