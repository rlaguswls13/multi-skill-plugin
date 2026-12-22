package com.msp.net.geojson;

import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class GeoJsonFeatureCodecTest {

    @Test
    void serializesAndParsesPointFeature() {
        var f = GeoJsonFeatureCodec.Feature.point("seoul-1", 126.978, 37.5665, Map.of("name", "Seoul", "pop", 9500000));
        String json = GeoJsonFeatureCodec.toGeoJson(f);
        assertTrue(json.contains("\"type\":\"Feature\""));
        assertTrue(json.contains("\"coordinates\":[126.978,37.5665]"));

        var parsed = GeoJsonFeatureCodec.parsePointFeature(json);
        assertEquals("seoul-1", parsed.id());
        assertEquals(126.978, parsed.coordinates().get(0).longitude(), 1e-6);
        assertEquals(37.5665, parsed.coordinates().get(0).latitude(), 1e-6);
    }

    @Test
    void serializesFeatureCollectionWithLineString() {
        var ls = GeoJsonFeatureCodec.Feature.lineString("r1",
                List.of(new GeoJsonFeatureCodec.Position(127.0, 37.5), new GeoJsonFeatureCodec.Position(127.1, 37.6)),
                Map.of("active", true));
        String fc = GeoJsonFeatureCodec.toFeatureCollection(List.of(ls));
        assertTrue(fc.startsWith("{\"type\":\"FeatureCollection\",\"features\":["));
        assertTrue(fc.contains("\"type\":\"LineString\""));
    }

    @Test
    void rejectsNonPointInParsePointFeature() {
        assertThrows(IllegalArgumentException.class,
                () -> GeoJsonFeatureCodec.parsePointFeature("{\"type\":\"Feature\",\"geometry\":{\"type\":\"Polygon\"}}"));
    }
}
