package com.msp.net.portrange;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class PortRangeListParserTest {

    @Test
    void parsesAndFormatsStandardPortSpecification() {
        PortRangeList list = PortRangeListParser.parse("80,443,8000-8080");
        assertEquals("80,443,8000-8080", list.toCanonicalString());
        assertEquals(83, list.portCount());
        assertTrue(list.contains(80));
        assertTrue(list.contains(443));
        assertTrue(list.contains(8000));
        assertTrue(list.contains(8042));
        assertTrue(list.contains(8080));
        assertFalse(list.contains(81));
        assertFalse(list.contains(8081));
        assertFalse(list.contains(0));
    }

    @Test
    void coalescesUnsortedOverlappingAndAdjacentRanges() {
        PortRangeList list = PortRangeListParser.parse("443, 80, 81, 82-85, 84-90, 443, 8080-8082, 8083");
        assertEquals("80-90,443,8080-8083", list.toCanonicalString());
        assertEquals(List.of(new PortRange(80, 90), new PortRange(443, 443), new PortRange(8080, 8083)), list.ranges());
        assertEquals(16, list.portCount());
    }

    @Test
    void expandsPortsAndSupportsUnion() {
        PortRangeList a = PortRangeListParser.parse("22,80-82");
        assertEquals(List.of(22, 80, 81, 82), a.expandPorts());

        PortRangeList b = PortRangeListParser.parse("83-85,443");
        PortRangeList merged = a.union(b);
        assertEquals("22,80-85,443", merged.toCanonicalString());
        assertEquals(8, merged.portCount());
    }

    @Test
    void handlesFullPortRangeBoundaries() {
        PortRangeList full = PortRangeListParser.parse("1-65535");
        assertEquals(65_535, full.portCount());
        assertTrue(full.contains(1));
        assertTrue(full.contains(65_535));
        assertFalse(full.contains(65_536));
        assertEquals("1-65535", PortRangeListParser.normalize("1-30000, 30001-65535"));
    }

    @Test
    void rejectsOutOfBoundsReversedLeadingZeroAndMalformedSpecs() {
        assertFalse(PortRangeListParser.isValid(null));
        assertFalse(PortRangeListParser.isValid("   "));
        assertFalse(PortRangeListParser.isValid("0,80"));
        assertFalse(PortRangeListParser.isValid("080"));
        assertFalse(PortRangeListParser.isValid("80,65536"));
        assertFalse(PortRangeListParser.isValid("8080-8000"));
        assertFalse(PortRangeListParser.isValid("80,,443"));
        assertFalse(PortRangeListParser.isValid("80-"));
        assertFalse(PortRangeListParser.isValid("-80"));
        assertThrows(IllegalArgumentException.class, () -> PortRangeListParser.parse("http,443"));
    }
}
