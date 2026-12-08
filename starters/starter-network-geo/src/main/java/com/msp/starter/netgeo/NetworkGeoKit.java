package com.msp.starter.netgeo;

import com.msp.net.geobbox.GeoBoundingBox;
import com.msp.net.geobbox.GeoBoundingBoxCalculator;
import com.msp.net.geobbox.GeoPoint;
import com.msp.net.ipanonymizer.IpAnonymizer;
import com.msp.net.ipanonymizer.IpVersion;
import com.msp.net.ipv4split.Ipv4Range;
import com.msp.net.ipv4split.Ipv4RangeSplitter;
import com.msp.net.publicsuffix.DomainParts;
import com.msp.net.publicsuffix.PublicSuffixMatcher;
import com.msp.net.punycode.PunycodeCodec;

import java.util.List;
import java.util.Optional;

/**
 * Unified zero-dependency Facade Kit for {@code starter-network-geo} (Group G03).
 *
 * <p>Aggregates 5 pure Java 21 network, DNS, IP, and geocoding single-skill modules:</p>
 * <ul>
 *     <li>IPv4 Range Splitter ({@link Ipv4RangeSplitter})</li>
 *     <li>GDPR IPv4/IPv6 Anonymizer ({@link IpAnonymizer})</li>
 *     <li>Public Suffix &amp; eTLD+1 Matcher ({@link PublicSuffixMatcher})</li>
 *     <li>RFC 3492 IDN Punycode Codec ({@link PunycodeCodec})</li>
 *     <li>WGS-84 Geo Bounding Box &amp; Haversine Calculator ({@link GeoBoundingBoxCalculator})</li>
 * </ul>
 */
public final class NetworkGeoKit {

    private NetworkGeoKit() {
    }

    // --- 1. IPv4 Range Splitter ---

    public static List<String> splitIpv4Range(String startIp, String endIp) {
        return Ipv4RangeSplitter.splitRange(startIp, endIp);
    }

    public static Ipv4Range expandIpv4Cidr(String cidr) {
        return Ipv4RangeSplitter.expandCidr(cidr);
    }

    public static boolean cidrContainsIpv4(String cidr, String ipv4) {
        return Ipv4RangeSplitter.contains(cidr, ipv4);
    }

    // --- 2. GDPR IP Anonymizer & Validator ---

    public static String anonymizeIp(String ip) {
        return IpAnonymizer.anonymize(ip);
    }

    public static String anonymizeIp(String ip, int ipv4Prefix, int ipv6Prefix) {
        return IpAnonymizer.anonymize(ip, ipv4Prefix, ipv6Prefix);
    }

    public static boolean isValidIp(String ip) {
        return IpAnonymizer.isValidIp(ip);
    }

    public static IpVersion detectIpVersion(String ip) {
        return IpAnonymizer.detectVersion(ip);
    }

    // --- 3. Public Suffix & eTLD+1 Matcher ---

    public static DomainParts parseDomain(String domain) {
        return PublicSuffixMatcher.parseDomain(domain);
    }

    public static String publicSuffix(String domain) {
        return PublicSuffixMatcher.extractPublicSuffix(domain);
    }

    public static Optional<String> registrableDomain(String domain) {
        return PublicSuffixMatcher.extractRegistrableDomain(domain);
    }

    public static PublicSuffixMatcher.Builder customPublicSuffixMatcher() {
        return PublicSuffixMatcher.builder();
    }

    // --- 4. RFC 3492 IDN Punycode Codec ---

    public static String idnToAscii(String domain) {
        return PunycodeCodec.toAscii(domain);
    }

    public static String idnToUnicode(String domain) {
        return PunycodeCodec.toUnicode(domain);
    }

    public static String punycodeEncode(String unicodeLabel) {
        return PunycodeCodec.encode(unicodeLabel);
    }

    public static String punycodeDecode(String punycodeLabel) {
        return PunycodeCodec.decode(punycodeLabel);
    }

    // --- 5. WGS-84 Geo Bounding Box & Haversine ---

    public static GeoBoundingBox boundingBox(double latitude, double longitude, double radiusKm) {
        return GeoBoundingBoxCalculator.calculate(latitude, longitude, radiusKm);
    }

    public static double haversineKm(double lat1, double lon1, double lat2, double lon2) {
        return GeoBoundingBoxCalculator.haversineDistanceKm(lat1, lon1, lat2, lon2);
    }

    public static boolean isWithinRadiusKm(GeoPoint center, GeoPoint candidate, double radiusKm) {
        return GeoBoundingBoxCalculator.isWithinRadius(center, candidate, radiusKm);
    }
}
