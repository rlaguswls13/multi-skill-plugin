package com.msp.obs.objsize;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class ObjectGraphSizeEstimatorTest {

    @Test
    void estimatesNestedCollectionsAndArrays() {
        var data = Map.of("nums", new int[100], "text", "hello world");
        var res = ObjectGraphSizeEstimator.estimate(data);
        assertTrue(res.estimatedBytes() >= 400L);
        assertEquals(5, res.objectCount());
    }

    @Test
    void handlesCyclicReferencesWithoutInfiniteLoop() {
        List<Object> cycle = new ArrayList<>();
        cycle.add(cycle);
        var res = ObjectGraphSizeEstimator.estimate(cycle);
        assertEquals(1, res.objectCount());
        assertTrue(res.estimatedBytes() > 0L);
    }

    @Test
    void returnsZeroForNullRoot() {
        var res = ObjectGraphSizeEstimator.estimate(null);
        assertEquals(0L, res.estimatedBytes());
        assertEquals(0, res.objectCount());
    }
}
