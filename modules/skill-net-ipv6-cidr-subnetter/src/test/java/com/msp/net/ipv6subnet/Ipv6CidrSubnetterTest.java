package com.msp.net.ipv6subnet;

import org.junit.jupiter.api.Test;

import java.math.BigInteger;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class Ipv6CidrSubnetterTest {

    @Test
    void parsesCidrAndComputesNetworkAndLastAddress() {
        Ipv6Cidr cidr = Ipv6CidrSubnetter.parseCidr("2001:0db8:abcd:1234::5678/48");
        assertEquals("2001:db8:abcd::", cidr.networkAddress());
        assertEquals("2001:db8:abcd:ffff:ffff:ffff:ffff:ffff", cidr.lastAddressString());
        assertEquals("2001:db8:abcd::/48", cidr.canonicalCidr());
        assertEquals(BigInteger.ONE.shiftLeft(80), cidr.addressCount());
    }

    @Test
    void handlesFullSpaceAndHostCidrBoundaries() {
        Ipv6Cidr full = Ipv6CidrSubnetter.parseCidr("::/0");
        assertEquals("::", full.networkAddress());
        assertEquals("ffff:ffff:ffff:ffff:ffff:ffff:ffff:ffff", full.lastAddressString());
        assertEquals(BigInteger.ONE.shiftLeft(128), full.addressCount());
        assertTrue(full.contains("fe80::1"));

        Ipv6Cidr host = Ipv6CidrSubnetter.parseCidr("::1/128");
        assertEquals("::1", host.networkAddress());
        assertEquals("::1", host.lastAddressString());
        assertEquals(BigInteger.ONE, host.addressCount());
        assertTrue(host.contains("0:0:0:0:0:0:0:1"));
        assertFalse(host.contains("::2"));
    }

    @Test
    void checksContainmentAndSubnetRelationships() {
        Ipv6Cidr parent = Ipv6CidrSubnetter.parseCidr("2001:db8::/32");
        Ipv6Cidr child = Ipv6CidrSubnetter.parseCidr("2001:db8:1::/48");
        Ipv6Cidr outside = Ipv6CidrSubnetter.parseCidr("2001:db9::/32");

        assertTrue(Ipv6CidrSubnetter.contains("2001:db8::/32", "2001:db8:ffff::1"));
        assertFalse(Ipv6CidrSubnetter.contains("2001:db8::/32", "2001:db9::1"));
        assertTrue(parent.contains(child));
        assertFalse(child.contains(parent));
        assertTrue(parent.overlaps(child));
        assertFalse(parent.overlaps(outside));
    }

    @Test
    void splitsPrefixIntoEqualSubnets() {
        List<String> subnets = Ipv6CidrSubnetter.splitToStrings("2001:db8:abcd::/48", 52);
        assertEquals(16, subnets.size());
        assertEquals("2001:db8:abcd::/52", subnets.get(0));
        assertEquals("2001:db8:abcd:1000::/52", subnets.get(1));
        assertEquals("2001:db8:abcd:f000::/52", subnets.get(15));
    }

    @Test
    void supportsRandomAccessSubnetAtForLargeSplits() {
        // /48 -> /64 has 65,536 subnets; test O(1) random access for /32 -> /64 (4 billion subnets)
        Ipv6Cidr sub = Ipv6CidrSubnetter.subnetAt("2001:db8::/32", 64, BigInteger.valueOf(0x00010002L));
        assertEquals("2001:db8:1:2::/64", sub.canonicalCidr());
        assertEquals("2001:db8:1:2:ffff:ffff:ffff:ffff", sub.lastAddressString());
    }

    @Test
    void parsesEmbeddedIpv4AndFormatsRfc5952AndExpanded() {
        BigInteger mapped = Ipv6CidrSubnetter.parseIpv6("::ffff:192.0.2.128");
        assertEquals("::ffff:c000:280", Ipv6CidrSubnetter.formatIpv6(mapped));
        assertEquals("0000:0000:0000:0000:0000:ffff:c000:0280", Ipv6CidrSubnetter.formatIpv6Expanded(mapped));

        // RFC 5952: do not shorten single 0 hextet
        BigInteger singleZero = Ipv6CidrSubnetter.parseIpv6("2001:db8:0:1:1:1:1:1");
        assertEquals("2001:db8:0:1:1:1:1:1", Ipv6CidrSubnetter.formatIpv6(singleZero));
    }

    @Test
    void rejectsInvalidCidrsAndExcessiveSplits() {
        assertThrows(IllegalArgumentException.class, () -> Ipv6CidrSubnetter.parseCidr("2001:db8::/129"));
        assertThrows(IllegalArgumentException.class, () -> Ipv6CidrSubnetter.parseCidr("2001:db8::/08"));
        assertThrows(IllegalArgumentException.class, () -> Ipv6CidrSubnetter.parseCidr("2001::db8::1/64"));
        assertThrows(IllegalArgumentException.class, () -> Ipv6CidrSubnetter.parseCidr("fe80::1%eth0/64"));
        assertThrows(IllegalArgumentException.class, () -> Ipv6CidrSubnetter.split("2001:db8::/48", 40));
        assertThrows(IllegalArgumentException.class, () -> Ipv6CidrSubnetter.split("2001:db8::/48", 128));
    }
}
