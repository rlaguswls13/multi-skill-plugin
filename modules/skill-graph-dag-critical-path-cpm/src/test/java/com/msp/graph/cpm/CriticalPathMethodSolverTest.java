package com.msp.graph.cpm;

import com.msp.graph.cpm.CriticalPathMethodSolver.TaskSpec;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class CriticalPathMethodSolverTest {

    @Test
    void computesMakespanSlackAndCriticalPath() {
        var tasks = List.of(
                new TaskSpec("A", 3, List.of()),
                new TaskSpec("B", 4, List.of("A")),
                new TaskSpec("C", 2, List.of("A")),
                new TaskSpec("D", 5, List.of("B", "C"))
        );
        var res = CriticalPathMethodSolver.solve(tasks);
        assertEquals(12L, res.makespan()); // A(3) -> B(4) -> D(5) = 12
        assertEquals(List.of("A", "B", "D"), res.criticalTasks());
        assertEquals(2L, res.schedules().get("C").slack());
        assertFalse(res.schedules().get("C").critical());
    }

    @Test
    void detectsCyclicDependencies() {
        var cyclic = List.of(
                new TaskSpec("A", 1, List.of("B")),
                new TaskSpec("B", 1, List.of("A"))
        );
        assertThrows(IllegalArgumentException.class, () -> CriticalPathMethodSolver.solve(cyclic));
    }

    @Test
    void rejectsUnknownDependencies() {
        assertThrows(IllegalArgumentException.class, () ->
                CriticalPathMethodSolver.solve(List.of(new TaskSpec("A", 1, List.of("MISSING")))));
    }
}
