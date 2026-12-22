package com.msp.http.servertiming;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class ServerTimingHeaderBuilderTest {

    @Test
    void buildsAndParsesMultipleServerTimingMetrics() {
        String header = new ServerTimingHeaderBuilder()
                .add("db", 53.25, "Primary DB")
                .addDescription("cache", "HIT")
                .addDuration("total", 120.5)
                .build();

        assertEquals("db;dur=53.25;desc=\"Primary DB\", cache;desc=\"HIT\", total;dur=120.50", header);
        List<ServerTimingHeaderBuilder.Metric> parsed = ServerTimingHeaderBuilder.parse(header);
        assertEquals(3, parsed.size());
        assertEquals(53.25, parsed.get(0).durationMs(), 0.001);
        assertEquals("Primary DB", parsed.get(0).description());
        assertEquals("HIT", parsed.get(1).description());
        assertNull(parsed.get(1).durationMs());
    }

    @Test
    void escapesQuotesInDescription() {
        String header = new ServerTimingHeaderBuilder()
                .add("app", 1.5, "phase \"render\"")
                .build();
        assertTrue(header.contains("\\\"render\\\""));
        assertEquals("phase \"render\"", ServerTimingHeaderBuilder.parse(header).get(0).description());
    }

    @Test
    void rejectsInvalidMetricTokenOrNegativeDuration() {
        assertThrows(IllegalArgumentException.class,
                () -> new ServerTimingHeaderBuilder().addDuration("bad name", 1.0));
        assertThrows(IllegalArgumentException.class,
                () -> new ServerTimingHeaderBuilder().addDuration("db", -1.0));
    }
}
