package com.msp.obs.timeline;

import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.time.Instant;

import static org.junit.jupiter.api.Assertions.*;

class IncidentTimelineBuilderTest {

    @Test
    void sortsOutOfOrderEventsComputesMttdMttrAndRendersMarkdown() {
        Instant t0 = Instant.parse("2026-12-15T10:00:00Z");
        var summary = new IncidentTimelineBuilder("INC-402")
                .add(t0.plusSeconds(1800), IncidentTimelineBuilder.Phase.RESOLVED, "sre", "Rollback done")
                .add(t0, IncidentTimelineBuilder.Phase.STARTED, "system", "DB pool exhausted")
                .add(t0.plusSeconds(120), IncidentTimelineBuilder.Phase.DETECTED, "alert", "Pager fired")
                .build();

        assertEquals(Duration.ofMinutes(2), summary.mttd());
        assertEquals(Duration.ofMinutes(30), summary.mttr());
        assertEquals(IncidentTimelineBuilder.Phase.STARTED, summary.orderedEvents().get(0).phase());
        String md = summary.toMarkdown();
        assertTrue(md.contains("# Incident Timeline: INC-402"));
        assertTrue(md.contains("PT2M"));
        assertTrue(md.contains("PT30M"));
    }

    @Test
    void leavesMttdAndMttrNullWhenPhasesAbsent() {
        var summary = new IncidentTimelineBuilder("INC-1")
                .add(Instant.now(), IncidentTimelineBuilder.Phase.NOTE, "ops", "Investigating")
                .build();
        assertNull(summary.mttd());
        assertNull(summary.mttr());
    }

    @Test
    void handlesEmptyTimeline() {
        var summary = new IncidentTimelineBuilder("INC-0").build();
        assertTrue(summary.orderedEvents().isEmpty());
    }
}
