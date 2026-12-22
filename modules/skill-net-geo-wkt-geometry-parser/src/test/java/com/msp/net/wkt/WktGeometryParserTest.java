package com.msp.net.wkt;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class WktGeometryParserTest {

    @Test
    void parsesAndSerializesPointAndLineString() {
        var pt = (WktGeometryParser.Point) WktGeometryParser.parse("POINT (126.978 37.5665)");
        assertEquals(126.978, pt.coord().x(), 1e-6);
        assertEquals("POINT (126.978 37.5665)", pt.toWkt());

        var ls = (WktGeometryParser.LineString) WktGeometryParser.parse("LINESTRING (0 0, 10 10, 20 5)");
        assertEquals(3, ls.coords().size());
        assertEquals("LINESTRING (0 0, 10 10, 20 5)", ls.toWkt());
    }

    @Test
    void parsesPolygonWithInteriorHoleRing() {
        String wkt = "POLYGON ((0 0, 10 0, 10 10, 0 10, 0 0), (2 2, 4 2, 4 4, 2 4, 2 2))";
        var poly = (WktGeometryParser.Polygon) WktGeometryParser.parse(wkt);
        assertEquals(2, poly.rings().size());
        assertEquals(5, poly.rings().get(0).size());
        assertEquals(wkt, poly.toWkt());
    }

    @Test
    void rejectsMalformedOrUnsupportedWkt() {
        assertThrows(IllegalArgumentException.class, () -> WktGeometryParser.parse("MULTIPOINT (0 0)"));
        assertThrows(IllegalArgumentException.class, () -> WktGeometryParser.parse("BROKEN"));
    }
}
