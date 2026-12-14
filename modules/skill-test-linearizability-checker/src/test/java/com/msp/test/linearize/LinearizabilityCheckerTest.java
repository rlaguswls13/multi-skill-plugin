package com.msp.test.linearize;

import com.msp.test.linearize.LinearizabilityChecker.HistoryOp;
import com.msp.test.linearize.LinearizabilityChecker.ReferenceModel;
import com.msp.test.linearize.LinearizabilityChecker.Transition;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class LinearizabilityCheckerTest {

    // Simple integer register: input null = READ, non-null = WRITE(v)
    private static final ReferenceModel<Integer, Integer, Integer> REGISTER = (state, input) ->
            input == null ? new Transition<>(state, state) : new Transition<>(input, input);

    @Test
    void acceptsLinearizableConcurrentRegisterHistory() {
        List<HistoryOp<Integer, Integer>> history = List.of(
                new HistoryOp<>("w1", 0, 10, 42, 42),
                new HistoryOp<>("r1", 5, 15, null, 42),
                new HistoryOp<>("r2", 12, 20, null, 42)
        );
        var res = LinearizabilityChecker.check(history, 0, REGISTER);
        assertTrue(res.linearizable());
        assertEquals(3, res.witnessOrder().size());
        assertEquals("w1", res.witnessOrder().get(0));
    }

    @Test
    void rejectsNonLinearizableStaleReadAfterWriteCompletes() {
        List<HistoryOp<Integer, Integer>> history = List.of(
                new HistoryOp<>("w1", 0, 5, 42, 42),
                new HistoryOp<>("r1", 6, 10, null, 0) // stale read after w1 completed!
        );
        var res = LinearizabilityChecker.check(history, 0, REGISTER);
        assertFalse(res.linearizable());
        assertTrue(res.witnessOrder().isEmpty());
    }

    @Test
    void handlesEmptyHistory() {
        var res = LinearizabilityChecker.check(List.of(), 0, REGISTER);
        assertTrue(res.linearizable());
    }
}
