package com.msp.msg.partition;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class PartitionKeyHashAssignerTest {

    @Test
    void assignsKeysDeterministicallyWithinBounds() {
        var assigner = new PartitionKeyHashAssigner(12);
        int p1 = assigner.partitionFor("order-42");
        int p2 = assigner.partitionFor("order-42");
        assertEquals(p1, p2);
        assertTrue(p1 >= 0 && p1 < 12);
    }

    @Test
    void supportsPinnedKeyOverridesAndUnpin() {
        var assigner = new PartitionKeyHashAssigner(8);
        assigner.pinKey("vip-tenant", 7);
        assertEquals(7, assigner.partitionFor("vip-tenant"));
        assigner.unpinKey("vip-tenant");
        int computed = assigner.partitionFor("vip-tenant");
        assertTrue(computed >= 0 && computed < 8);
    }

    @Test
    void distributesKeysReasonablyEvenlyAcrossPartitions() {
        var assigner = new PartitionKeyHashAssigner(8);
        List<String> keys = new ArrayList<>();
        for (int i = 0; i < 800; i++) keys.add("user-" + i);
        Map<Integer, Long> dist = assigner.distribution(keys);
        assertEquals(8, dist.size());
        for (long count : dist.values()) {
            assertTrue(count > 50 && count < 150, "Unexpected skew: " + dist);
        }
    }

    @Test
    void rejectsInvalidPartitionArguments() {
        assertThrows(IllegalArgumentException.class, () -> new PartitionKeyHashAssigner(0));
        var assigner = new PartitionKeyHashAssigner(4);
        assertThrows(IllegalArgumentException.class, () -> assigner.pinKey("k", 4));
        assertThrows(IllegalArgumentException.class, () -> assigner.pinKey("k", -1));
    }
}
