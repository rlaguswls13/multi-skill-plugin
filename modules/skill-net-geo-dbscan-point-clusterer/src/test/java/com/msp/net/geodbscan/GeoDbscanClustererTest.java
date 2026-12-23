package com.msp.net.geodbscan;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class GeoDbscanClustererTest {

    @Test
    void separatesTwoDenseClustersAndNoiseOutlier() {
        var pts = List.of(
                new GeoDbscanClusterer.GeoPoint("s1", 37.5665, 126.9780),
                new GeoDbscanClusterer.GeoPoint("s2", 37.5668, 126.9782),
                new GeoDbscanClusterer.GeoPoint("s3", 37.5662, 126.9779),
                new GeoDbscanClusterer.GeoPoint("b1", 35.1796, 129.0756),
                new GeoDbscanClusterer.GeoPoint("b2", 35.1799, 129.0758),
                new GeoDbscanClusterer.GeoPoint("b3", 35.1794, 129.0755),
                new GeoDbscanClusterer.GeoPoint("outlier", 33.4996, 126.5312)
        );
        var res = GeoDbscanClusterer.cluster(pts, 500.0, 3);
        assertEquals(2, res.clusters().size());
        assertEquals(1, res.noise().size());
        assertEquals("outlier", res.noise().get(0).id());
    }

    @Test
    void handlesEmptyInput() {
        var res = GeoDbscanClusterer.cluster(List.of(), 100.0, 2);
        assertTrue(res.clusters().isEmpty());
        assertTrue(res.noise().isEmpty());
    }

    @Test
    void rejectsInvalidParameters() {
        assertThrows(IllegalArgumentException.class, () -> GeoDbscanClusterer.cluster(List.of(), 0, 2));
    }
}
