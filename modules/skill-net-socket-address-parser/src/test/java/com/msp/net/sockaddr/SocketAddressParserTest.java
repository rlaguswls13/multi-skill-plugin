package com.msp.net.sockaddr;

import org.junit.jupiter.api.Test;

import java.net.InetSocketAddress;

import static org.junit.jupiter.api.Assertions.*;

class SocketAddressParserTest {

    @Test
    void parsesHostnameAndIpv4WithExplicitPort() {
        ParsedSocketAddress host = SocketAddressParser.parse("api-v2.example.com:443");
        assertEquals("api-v2.example.com", host.host());
        assertEquals(443, host.port());
        assertEquals(HostType.HOSTNAME, host.hostType());
        assertTrue(host.portExplicit());
        assertEquals("api-v2.example.com:443", host.toCanonicalString());

        ParsedSocketAddress ipv4 = SocketAddressParser.parse("192.168.10.25:5432");
        assertEquals("192.168.10.25", ipv4.host());
        assertEquals(5432, ipv4.port());
        assertEquals(HostType.IPV4, ipv4.hostType());
        assertTrue(ipv4.portExplicit());
    }

    @Test
    void parsesBracketedIpv6WithExplicitPortAndEmbeddedIpv4() {
        ParsedSocketAddress v6 = SocketAddressParser.parse("[2001:db8::1]:8443");
        assertEquals("2001:db8::1", v6.host());
        assertEquals(8443, v6.port());
        assertEquals(HostType.IPV6, v6.hostType());
        assertTrue(v6.portExplicit());
        assertEquals("[2001:db8::1]:8443", v6.toCanonicalString());

        ParsedSocketAddress mapped = SocketAddressParser.parse("[::ffff:192.0.2.128]:80");
        assertEquals("::ffff:192.0.2.128", mapped.host());
        assertEquals(HostType.IPV6, mapped.hostType());

        InetSocketAddress unresolved = v6.toUnresolvedInetSocketAddress();
        assertTrue(unresolved.isUnresolved());
        assertEquals(8443, unresolved.getPort());
    }

    @Test
    void appliesDefaultPortWhenOmittedForHostnameIpv4AndIpv6() {
        ParsedSocketAddress host = SocketAddressParser.parse("redis.internal", 6379);
        assertEquals("redis.internal", host.host());
        assertEquals(6379, host.port());
        assertEquals(HostType.HOSTNAME, host.hostType());
        assertFalse(host.portExplicit());

        ParsedSocketAddress ipv4 = SocketAddressParser.parse("10.0.0.5", 8080);
        assertEquals(HostType.IPV4, ipv4.hostType());
        assertEquals(8080, ipv4.port());
        assertFalse(ipv4.portExplicit());

        ParsedSocketAddress bracketedV6 = SocketAddressParser.parse("[::1]", 9090);
        assertEquals("::1", bracketedV6.host());
        assertEquals(9090, bracketedV6.port());
        assertEquals(HostType.IPV6, bracketedV6.hostType());
        assertFalse(bracketedV6.portExplicit());

        ParsedSocketAddress bareV6 = SocketAddressParser.parse("2001:db8::42", 443);
        assertEquals("2001:db8::42", bareV6.host());
        assertEquals(443, bareV6.port());
        assertEquals(HostType.IPV6, bareV6.hostType());
        assertFalse(bareV6.portExplicit());
    }

    @Test
    void explicitPortOverridesDefaultPort() {
        ParsedSocketAddress parsed = SocketAddressParser.parse("db.prod.local:15432", 5432);
        assertEquals(15432, parsed.port());
        assertTrue(parsed.portExplicit());
    }

    @Test
    void rejectsInvalidHostsPortsAndBracketMisuse() {
        assertFalse(SocketAddressParser.isValid(null));
        assertFalse(SocketAddressParser.isValid(""));
        assertFalse(SocketAddressParser.isValid("example.com"));
        assertFalse(SocketAddressParser.isValid("2001:db8::1"));
        assertFalse(SocketAddressParser.isValid("[example.com]:80"));
        assertFalse(SocketAddressParser.isValid("[192.168.1.1]:80"));
        assertFalse(SocketAddressParser.isValid("999.999.999.999:80"));
        assertFalse(SocketAddressParser.isValid("192.168.01.1:80"));
        assertFalse(SocketAddressParser.isValid("-bad.example.com:80"));
        assertFalse(SocketAddressParser.isValid("example.com:0"));
        assertFalse(SocketAddressParser.isValid("example.com:65536"));
        assertFalse(SocketAddressParser.isValid("example.com:080"));
        assertFalse(SocketAddressParser.isValid("example.com:80 "));
        assertThrows(IllegalArgumentException.class, () -> SocketAddressParser.parse("localhost", 0));
    }
}
