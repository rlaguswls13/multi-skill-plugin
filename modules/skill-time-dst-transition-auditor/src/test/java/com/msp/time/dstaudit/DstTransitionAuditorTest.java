package com.msp.time.dstaudit;

import org.junit.jupiter.api.Test;

import java.time.ZoneId;

import static org.junit.jupiter.api.Assertions.*;

class DstTransitionAuditorTest {

    @Test
    void findsTwoDstTransitionsForNewYork() {
        var events = DstTransitionAuditor.auditYear(ZoneId.of("America/New_York"), 2026);
        assertEquals(2, events.size());
        assertEquals(DstTransitionAuditor.TransitionKind.SPRING_FORWARD_GAP, events.get(0).kind());
        assertEquals(DstTransitionAuditor.TransitionKind.FALL_BACK_OVERLAP, events.get(1).kind());
        assertTrue(DstTransitionAuditor.observesDst(ZoneId.of("America/New_York"), 2026));
    }

    @Test
    void returnsEmptyForNonDstZoneSeoul() {
        assertTrue(DstTransitionAuditor.auditYear(ZoneId.of("Asia/Seoul"), 2026).isEmpty());
        assertFalse(DstTransitionAuditor.observesDst(ZoneId.of("Asia/Seoul"), 2026));
    }

    @Test
    void rejectsNullZone() {
        assertThrows(NullPointerException.class, () -> DstTransitionAuditor.auditYear(null, 2026));
    }
}
