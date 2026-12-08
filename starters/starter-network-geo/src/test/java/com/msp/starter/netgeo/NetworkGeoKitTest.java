package com.msp.starter.netgeo;

import com.msp.net.geobbox.GeoBoundingBox;
import com.msp.net.geobbox.GeoPoint;
import com.msp.net.ipanonymizer.IpVersion;
import com.msp.net.ipv4split.Ipv4Range;
import com.msp.net.publicsuffix.DomainParts;
import org.junit.jupiter.api.Test;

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
}
