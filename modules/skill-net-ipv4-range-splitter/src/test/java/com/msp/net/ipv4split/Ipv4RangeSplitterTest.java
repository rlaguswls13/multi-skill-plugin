package com.msp.net.ipv4split;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class Ipv4RangeSplitterTest {

    @Test
    void splitExactSingleCidrBlock() {
        List<String> cidrs = Ipv4RangeSplitter.splitRange("192.168.0.0", "192.168.3.255");
        assertEquals(List.of("192.168.0.0/22"), cidrs);
    }

    @Test
    void splitArbitraryUnalignedRangeIntoMinimalCidrs() {
        List<String> cidrs = Ipv4RangeSplitter.splitRange("192.168.1.1", "192.168.1.4");
        assertEquals(List.of("192.168.1.1/32", "192.168.1.2/31", "192.168.1.4/32"), cidrs);

        // Verify total address coverage matches exactly
        long total = cidrs.stream()
                .map(Ipv4RangeSplitter::expandCidr)
                .mapToLong(Ipv4Range::addressCount)
                .sum();
        assertEquals(4L, total);
    }

    @Test
    void splitSingleIpAndFullIpv4Space() {
        assertEquals(List.of("10.20.30.40/32"),
                Ipv4RangeSplitter.splitRange("10.20.30.40", "10.20.30.40"));
        assertEquals(List.of("0.0.0.0/0"),
                Ipv4RangeSplitter.splitRange("0.0.0.0", "255.255.255.255"));
        assertEquals(List.of("255.255.255.254/31"),
                Ipv4RangeSplitter.splitRange("255.255.255.254", "255.255.255.255"));
    }

    @Test
    void expandCidrComputesNetworkAndBroadcast() {
        Ipv4Range range = Ipv4RangeSplitter.expandCidr("10.0.1.77/24");
        assertEquals("10.0.1.0", range.startIp());
        assertEquals("10.0.1.255", range.endIp());
        assertEquals(256L, range.addressCount());

        Ipv4Range fullSpace = Ipv4RangeSplitter.expandCidr("0.0.0.0/0");
        assertEquals("0.0.0.0", fullSpace.startIp());
        assertEquals("255.255.255.255", fullSpace.endIp());
        assertEquals(4_294_967_296L, fullSpace.addressCount());
    }

    @Test
    void containsChecksCidrAndRangeBoundaries() {
        assertTrue(Ipv4RangeSplitter.contains("172.16.0.0/16", "172.16.255.255"));
        assertTrue(Ipv4RangeSplitter.contains("172.16.0.0/16", "172.16.0.0"));
        assertFalse(Ipv4RangeSplitter.contains("172.16.0.0/16", "172.17.0.0"));

        assertTrue(Ipv4RangeSplitter.containsInRange("10.0.0.10", "10.0.0.20", "10.0.0.15"));
        assertFalse(Ipv4RangeSplitter.containsInRange("10.0.0.10", "10.0.0.20", "10.0.0.21"));
    }

    @Test
    void rejectsInvalidInputsAndInvertedRanges() {
        assertThrows(IllegalArgumentException.class,
                () -> Ipv4RangeSplitter.splitRange("192.168.1.10", "192.168.1.5"));
        assertThrows(IllegalArgumentException.class,
                () -> Ipv4RangeSplitter.parseIpv4("192.168.01.1"));
        assertThrows(IllegalArgumentException.class,
                () -> Ipv4RangeSplitter.parseIpv4("256.0.0.1"));
        assertThrows(IllegalArgumentException.class,
                () -> Ipv4RangeSplitter.parseIpv4("10.0.0."));
        assertThrows(IllegalArgumentException.class,
                () -> Ipv4RangeSplitter.expandCidr("10.0.0.0/33"));
        assertThrows(IllegalArgumentException.class,
                () -> Ipv4RangeSplitter.expandCidr("10.0.0.0"));
    }
}
