package com.msp.fmt.geojsonwkt;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class GeoJsonWktConverterTest {

    @Test
    void convertsPointBidirectionally() {
        String gj = "{\"type\":\"Point\",\"coordinates\":[126.978,37.5665]}";
        String wkt = GeoJsonWktConverter.geoJsonToWkt(gj);
        assertEquals("POINT (126.978 37.5665)", wkt);
        assertEquals(gj, GeoJsonWktConverter.wktToGeoJson(wkt));
    }

    @Test
    void convertsLineStringBidirectionally() {
        String gj = "{\"type\":\"LineString\",\"coordinates\":[[0,0],[10,10],[20,0]]}";
        String wkt = GeoJsonWktConverter.geoJsonToWkt(gj);
        assertEquals("LINESTRING (0 0, 10 10, 20 0)", wkt);
        assertEquals(gj, GeoJsonWktConverter.wktToGeoJson(wkt));
    }

    @Test
    void convertsPolygonBidirectionally() {
        String gj = "{\"type\":\"Polygon\",\"coordinates\":[[[0,0],[10,0],[10,10],[0,10],[0,0]]]}";
        String wkt = GeoJsonWktConverter.geoJsonToWkt(gj);
        assertEquals("POLYGON ((0 0, 10 0, 10 10, 0 10, 0 0))", wkt);
        assertEquals(gj, GeoJsonWktConverter.wktToGeoJson(wkt));
    }
}
