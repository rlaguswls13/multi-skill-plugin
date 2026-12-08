package com.msp.starter.netgeo;

import com.msp.net.geobbox.GeoBoundingBox;
import com.msp.net.geobbox.GeoPoint;
import com.msp.net.ipanonymizer.IpVersion;
import com.msp.net.ipv4split.Ipv4Range;
import com.msp.net.ipv6subnet.Ipv6Cidr;
import com.msp.net.macaddr.MacAddress;
import com.msp.net.macaddr.MacFormat;
import com.msp.net.macaddr.MacType;
import com.msp.net.portrange.PortRangeList;
import com.msp.net.publicsuffix.DomainParts;
import com.msp.net.sockaddr.HostType;
import com.msp.net.sockaddr.ParsedSocketAddress;
import org.junit.jupiter.api.Test;

import java.math.BigInteger;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;

class NetworkGeoKitTest {

    @Test
    void splitsAndExpandsIpv4RangesViaFacade() {
        List<String> cidrs = NetworkGeoKit.splitIpv4Range("192.168.1.1", "192.168.1.4");
        assertEquals(List.of("192.168.1.1/32", "192.168.1.2/31", "192.168.1.4/32"), cidrs);

        Ipv4Range range = NetworkGeoKit.expandIpv4Cidr("10.0.0.0/24");
        assertEquals("10.0.0.0", range.startIp());
        assertEquals("10.0.0.255", range.endIp());
        assertTrue(NetworkGeoKit.cidrContainsIpv4("10.0.0.0/24", "10.0.0.42"));
    }

    @Test
    void anonymizesIpv4AndIpv6UnderGdprDefaultsViaFacade() {
        assertEquals("198.51.100.0", NetworkGeoKit.anonymizeIp("198.51.100.77"));
        assertEquals("2001:db8:abcd::", NetworkGeoKit.anonymizeIp("2001:db8:abcd:1234::5678"));
        assertEquals("198.51.0.0", NetworkGeoKit.anonymizeIp("198.51.100.77", 16, 48));
        assertEquals(IpVersion.IPV6, NetworkGeoKit.detectIpVersion("2001:db8::1"));
        assertTrue(NetworkGeoKit.isValidIp("198.51.100.77"));
    }

    @Test
    void extractsPublicSuffixAndRegistrableDomainViaFacade() {
        DomainParts parts = NetworkGeoKit.parseDomain("api.payment.shop.co.kr");
        assertEquals("co.kr", parts.publicSuffix());
        assertEquals("shop.co.kr", parts.registrableDomain());
        assertEquals("api.payment", parts.subdomain());
        assertEquals(Optional.of("bbc.co.uk"), NetworkGeoKit.registrableDomain("news.bbc.co.uk"));
    }

    @Test
    void convertsIdnDomainsToAsciiAndBackViaFacade() {
        String ascii = NetworkGeoKit.idnToAscii("한국.kr");
        assertEquals("xn--3e0b707e.kr", ascii);
        assertEquals("한국.kr", NetworkGeoKit.idnToUnicode(ascii));

        assertEquals("xn--mnchen-3ya.de", NetworkGeoKit.idnToAscii("münchen.de"));
        assertEquals("münchen.de", NetworkGeoKit.idnToUnicode("xn--mnchen-3ya.de"));
    }

    @Test
    void calculatesBoundingBoxAndHaversineDistanceViaFacade() {
        GeoBoundingBox seoulBox = NetworkGeoKit.boundingBox(37.5665, 126.9780, 15.0);
        assertTrue(seoulBox.contains(37.4979, 127.0276));
        assertFalse(seoulBox.contains(35.1796, 129.0756));

        double distKm = NetworkGeoKit.haversineKm(37.5665, 126.9780, 35.1796, 129.0756);
        assertEquals(325.0, distKm, 2.0);
        assertTrue(NetworkGeoKit.isWithinRadiusKm(
                new GeoPoint(37.5665, 126.9780), new GeoPoint(37.4979, 127.0276), 10.0));
    }

    @Test
    void combinesIdnPunycodeAndPublicSuffixPipeline() {
        // Real-world DNS pipeline: normalize Korean IDN -> Punycode -> extract eTLD+1
        String unicodeDomain = "서울.한국.co.kr";
        String asciiDomain = NetworkGeoKit.idnToAscii(unicodeDomain);
        assertEquals("xn--2i4bq6h.xn--3e0b707e.co.kr", asciiDomain);

        DomainParts parts = NetworkGeoKit.parseDomain(asciiDomain);
        assertEquals("co.kr", parts.publicSuffix());
        assertEquals("xn--3e0b707e.co.kr", parts.registrableDomain());
        assertEquals("한국.co.kr", NetworkGeoKit.idnToUnicode(parts.registrableDomain()));
    }

    // --- Batch 2 Integration Tests ---

    @Test
    void parsesAndSplitsIpv6CidrsViaFacade() {
        Ipv6Cidr cidr = NetworkGeoKit.parseIpv6Cidr("2001:db8:abcd::42/48");
        assertEquals("2001:db8:abcd::/48", cidr.canonicalCidr());
        assertTrue(NetworkGeoKit.ipv6CidrContains("2001:db8:abcd::/48", "2001:db8:abcd:9999::1"));
        assertFalse(NetworkGeoKit.ipv6CidrContains("2001:db8:abcd::/48", "2001:db8:abce::1"));

        List<String> subnets = NetworkGeoKit.splitIpv6Cidr("2001:db8:abcd::/48", 52);
        assertEquals(16, subnets.size());
        assertEquals("2001:db8:abcd:f000::/52", subnets.get(15));
        assertEquals("2001:db8:abcd:1000::/52",
                NetworkGeoKit.ipv6SubnetAt("2001:db8:abcd::/48", 52, BigInteger.ONE).canonicalCidr());
    }

    @Test
    void performsIpv4CidrSetAlgebraViaFacade() {
        assertEquals(List.of("10.0.0.0/23"),
                NetworkGeoKit.coalesceIpv4Cidrs(List.of("10.0.0.0/24", "10.0.1.0/24")));
        assertEquals(List.of("10.0.0.0/24", "192.168.1.0/24"),
                NetworkGeoKit.unionIpv4Cidrs(List.of("10.0.0.0/24"), List.of("192.168.1.0/24")));
        assertEquals(List.of("10.0.0.128/25"),
                NetworkGeoKit.intersectIpv4Cidrs(List.of("10.0.0.0/24"), List.of("10.0.0.128/25")));
        assertEquals(List.of("10.0.0.0/25"),
                NetworkGeoKit.subtractIpv4Cidrs(List.of("10.0.0.0/24"), List.of("10.0.0.128/25")));
    }

    @Test
    void parsesNormalizesAndExtractsOuiFromMacAddressesViaFacade() {
        MacAddress mac = NetworkGeoKit.parseMac("001a.2b3c.4d5e");
        assertEquals(MacType.EUI_48, mac.type());
        assertTrue(mac.isUnicast());
        assertTrue(mac.isUniversallyAdministered());
        assertEquals("00:1A:2B", NetworkGeoKit.extractMacOui("001a.2b3c.4d5e"));
        assertEquals("00-1A-2B-3C-4D-5E", NetworkGeoKit.normalizeMac("001a.2b3c.4d5e", MacFormat.HYPHEN_UPPER));
    }

    @Test
    void parsesCoalescesAndChecksPortRangesViaFacade() {
        PortRangeList ports = NetworkGeoKit.parsePortRanges("443, 80, 8000-8050, 8051-8080");
        assertEquals("80,443,8000-8080", ports.toCanonicalString());
        assertEquals(83, ports.portCount());
        assertTrue(NetworkGeoKit.portRangeContains("80,443,8000-8080", 8042));
        assertFalse(NetworkGeoKit.portRangeContains("80,443,8000-8080", 22));
        assertEquals("80-82,443", NetworkGeoKit.normalizePortRanges("82,80,81,443"));
    }

    @Test
    void parsesHostnameIpv4AndBracketedIpv6SocketAddressesViaFacade() {
        ParsedSocketAddress v6 = NetworkGeoKit.parseSocketAddress("[2001:db8::1]:8443");
        assertEquals("2001:db8::1", v6.host());
        assertEquals(8443, v6.port());
        assertEquals(HostType.IPV6, v6.hostType());

        ParsedSocketAddress withDefault = NetworkGeoKit.parseSocketAddress("db.internal", 5432);
        assertEquals("db.internal:5432", withDefault.toCanonicalString());
        assertFalse(withDefault.portExplicit());
        assertTrue(NetworkGeoKit.isValidSocketAddress("10.0.0.1:8080"));
        assertFalse(NetworkGeoKit.isValidSocketAddress("10.0.0.1:70000"));
    }

    @Test
    void combinesSocketAddressPortRangeAndIpv6ContainmentFirewallPipeline() {
        // Real-world firewall rule check: parse incoming endpoint -> check IPv6 CIDR + allowed port range
        ParsedSocketAddress endpoint = NetworkGeoKit.parseSocketAddress("[2001:db8:abcd::99]:8080");
        assertTrue(NetworkGeoKit.ipv6CidrContains("2001:db8:abcd::/48", endpoint.host()));
        assertTrue(NetworkGeoKit.portRangeContains("80,443,8000-8080", endpoint.port()));
    }
}
