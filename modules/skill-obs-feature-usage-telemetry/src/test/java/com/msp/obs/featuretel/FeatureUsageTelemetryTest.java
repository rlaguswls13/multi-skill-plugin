package com.msp.obs.featuretel;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class FeatureUsageTelemetryTest {

    @Test
    void tracksCallCountsAndUniqueUsers() {
        var tel = new FeatureUsageTelemetry();
        tel.recordUsage("export-csv", "u1");
        tel.recordUsage("export-csv", "u1");
        tel.recordUsage("export-csv", "u2");

        var st = tel.statsOf("export-csv");
        assertEquals(3L, st.totalCalls());
        assertEquals(2L, st.uniqueUsers());
        assertEquals(1, tel.snapshot().size());
    }

    @Test
    void handlesAnonymousCallsAndUnknownFeatures() {
        var tel = new FeatureUsageTelemetry();
        tel.recordUsage("public-view", null);
        assertEquals(1L, tel.statsOf("public-view").totalCalls());
        assertEquals(0L, tel.statsOf("public-view").uniqueUsers());
        assertEquals(0L, tel.statsOf("unknown").totalCalls());
    }

    @Test
    void rejectsNullFeatureName() {
        assertThrows(NullPointerException.class, () -> new FeatureUsageTelemetry().recordUsage(null, "u1"));
    }
}
