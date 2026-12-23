package com.msp.fin.splitbill;

import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class SplitBillDebtSimplifierTest {

    @Test
    void simplifiesThreeWayDebtToMinimalTransfers() {
        List<SplitBillDebtSimplifier.Transfer> transfers = SplitBillDebtSimplifier.simplify(Map.of(
                "Alice", new BigDecimal("60"),
                "Bob", new BigDecimal("-40"),
                "Carol", new BigDecimal("-20")
        ));
        assertEquals(2, transfers.size());
        assertEquals("Bob", transfers.get(0).fromParticipant());
        assertEquals("Alice", transfers.get(0).toParticipant());
        assertEquals(0, transfers.get(0).amount().compareTo(new BigDecimal("40")));
    }

    @Test
    void returnsEmptyListWhenAllZero() {
        assertTrue(SplitBillDebtSimplifier.simplify(Map.of("A", BigDecimal.ZERO, "B", BigDecimal.ZERO)).isEmpty());
    }

    @Test
    void rejectsNonZeroSum() {
        assertThrows(IllegalArgumentException.class, () ->
                SplitBillDebtSimplifier.simplify(Map.of("A", new BigDecimal("10"), "B", new BigDecimal("-5"))));
    }
}
