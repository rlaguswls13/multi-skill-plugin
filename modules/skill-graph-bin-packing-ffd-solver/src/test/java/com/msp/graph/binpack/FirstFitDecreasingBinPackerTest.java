package com.msp.graph.binpack;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class FirstFitDecreasingBinPackerTest {

    @Test
    void packsClassicFfdInstanceIntoOptimalBinCount() {
        List<PackItem<String>> items = List.of(
                new PackItem<>("pod-a", 4.0),
                new PackItem<>("pod-b", 8.0),
                new PackItem<>("pod-c", 1.0),
                new PackItem<>("pod-d", 4.0),
                new PackItem<>("pod-e", 2.0),
                new PackItem<>("pod-f", 1.0)
        );

        BinPackingResult<String> result = FirstFitDecreasingBinPacker.pack(items, 10.0);

        assertEquals(2, result.binCount());
        assertEquals(1.0, result.bins().get(0).utilizationRatio(), 1e-9);
        assertEquals(1.0, result.bins().get(1).utilizationRatio(), 1e-9);
        assertEquals(1.0, result.averageUtilization(), 1e-9);
        assertEquals(20.0, result.totalUsedCapacity(), 1e-9);
        assertEquals(List.of("pod-b", "pod-e"),
                result.bins().get(0).items().stream().map(PackItem::item).toList());
    }

    @Test
    void computesPerBinAndOverallUtilizationRatios() {
        List<PackItem<String>> items = List.of(
                new PackItem<>("svc-1", 6.0),
                new PackItem<>("svc-2", 6.0),
                new PackItem<>("svc-3", 3.0)
        );

        BinPackingResult<String> result = FirstFitDecreasingBinPacker.pack(items, 10.0);

        assertEquals(2, result.binCount());
        assertEquals(0.9, result.bins().get(0).utilizationRatio(), 1e-9);
        assertEquals(1.0, result.bins().get(0).remainingCapacity(), 1e-9);
        assertEquals(0.6, result.bins().get(1).utilizationRatio(), 1e-9);
        assertEquals(4.0, result.bins().get(1).remainingCapacity(), 1e-9);
        assertEquals(0.75, result.averageUtilization(), 1e-9);
        assertEquals(0.75, result.overallUtilization(), 1e-9);
    }

    @Test
    void rejectsOversizedItemExceedingBinCapacity() {
        List<PackItem<String>> items = List.of(
                new PackItem<>("small", 4.0),
                new PackItem<>("huge", 16.5)
        );

        IllegalArgumentException ex = assertThrows(
                IllegalArgumentException.class,
                () -> FirstFitDecreasingBinPacker.pack(items, 16.0));
        assertTrue(ex.getMessage().contains("Oversized"));
        assertTrue(ex.getMessage().contains("huge"));
    }

    @Test
    void rejectsInvalidCapacitiesAndItemSizes() {
        assertThrows(IllegalArgumentException.class, () -> new PackItem<>("x", 0.0));
        assertThrows(IllegalArgumentException.class, () -> new PackItem<>("x", -2.0));
        assertThrows(IllegalArgumentException.class, () -> new PackItem<>("x", Double.NaN));
        assertThrows(IllegalArgumentException.class, () -> FirstFitDecreasingBinPacker.pack(List.of(), 0.0));
        assertThrows(IllegalArgumentException.class, () -> FirstFitDecreasingBinPacker.pack(List.of(), -10.0));
        assertThrows(IllegalArgumentException.class, () -> FirstFitDecreasingBinPacker.pack(List.of(), Double.POSITIVE_INFINITY));
    }

    @Test
    void handlesEmptyInputGracefully() {
        BinPackingResult<String> result = FirstFitDecreasingBinPacker.pack(List.of(), 8.0);

        assertEquals(0, result.binCount());
        assertEquals(0.0, result.averageUtilization(), 1e-9);
        assertEquals(0.0, result.overallUtilization(), 1e-9);
        assertEquals(0.0, result.totalUsedCapacity(), 1e-9);
    }

    @Test
    void handlesFloatingPointBoundaryWithoutSpuriousExtraBin() {
        List<PackItem<String>> items = List.of(
                new PackItem<>("a", 0.1),
                new PackItem<>("b", 0.2)
        );

        BinPackingResult<String> result = FirstFitDecreasingBinPacker.pack(items, 0.3);

        assertEquals(1, result.binCount());
        assertEquals(1.0, result.bins().get(0).utilizationRatio(), 1e-9);
        assertEquals(0.0, result.bins().get(0).remainingCapacity(), 1e-9);
    }
}
