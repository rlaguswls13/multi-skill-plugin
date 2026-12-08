package com.msp.net.ipanonymizer;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class IpAnonymizerTest {

    @Test
    void anonymizeIpv4DefaultAndCustomPrefixes() {
        assertEquals("203.0.113.0", IpAnonymizer.anonymize("203.0.113.45"));
        assertEquals("203.0.0.0", IpAnonymizer.anonymizeIpv4("203.0.113.45", 16));
        assertEquals("203.0.113.32", IpAnonymizer.anonymizeIpv4("203.0.113.45", 27));
        assertEquals("0.0.0.0", IpAnonymizer.anonymizeIpv4("203.0.113.45", 0));
        assertEquals("203.0.113.45", IpAnonymizer.anonymizeIpv4("203.0.113.45", 32));
    }

    @Test
    void anonymizeIpv6Default48AndCustomPrefixes() {
        assertEquals("2001:db8:85a3::",
                IpAnonymizer.anonymize("2001:0db8:85a3:0000:0000:8a2e:0370:7334"));
        assertEquals("2001:db8:85a3:1234::",
                IpAnonymizer.anonymizeIpv6("2001:DB8:85A3:1234:5678:9ABC:DEF0:1", 64));
        assertEquals("2001:db8::",
                IpAnonymizer.anonymizeIpv6("2001:db8::1", 32));
        assertEquals("::",
                IpAnonymizer.anonymizeIpv6("2001:db8::1", 0));
    }

    @Test
    void anonymizeCompressedAndIpv4MappedIpv6() {
        assertEquals("::", IpAnonymizer.anonymize("::1"));
        assertEquals("::ffff:c000:200", IpAnonymizer.anonymizeIpv6("::ffff:192.0.2.128", 120));
        assertEquals("fe80::", IpAnonymizer.anonymizeIpv6("fe80::1ff:fe23:4567:890a", 16));
    }

    @Test
    void detectVersionAndValidationOffline() {
        assertEquals(IpVersion.IPV4, IpAnonymizer.detectVersion("127.0.0.1"));
        assertEquals(IpVersion.IPV6, IpAnonymizer.detectVersion("::1"));
        assertTrue(IpAnonymizer.isValidIp("10.0.0.1"));
        assertTrue(IpAnonymizer.isValidIp("2001:db8::8a2e:370:7334"));

        assertFalse(IpAnonymizer.isValidIp("example.com"));
        assertFalse(IpAnonymizer.isValidIp("999.1.2.3"));
        assertFalse(IpAnonymizer.isValidIp("2001::db8::1"));
        assertFalse(IpAnonymizer.isValidIp("2001:db8:1:2:3:4:5:6:7"));
        assertFalse(IpAnonymizer.isValidIp(null));
    }

    @Test
    void rejectsInvalidPrefixAndMalformedAddresses() {
        assertThrows(IllegalArgumentException.class, () -> IpAnonymizer.anonymize("not-an-ip"));
        assertThrows(IllegalArgumentException.class, () -> IpAnonymizer.anonymizeIpv4("10.0.0.1", 33));
        assertThrows(IllegalArgumentException.class, () -> IpAnonymizer.anonymizeIpv4("10.0.0.1", -1));
        assertThrows(IllegalArgumentException.class, () -> IpAnonymizer.anonymizeIpv6("2001:db8::1", 129));
        assertThrows(IllegalArgumentException.class, () -> IpAnonymizer.anonymizeIpv6(":1:2:3:4:5:6:7", 48));
    }
}
