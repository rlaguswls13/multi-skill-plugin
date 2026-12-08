package com.msp.starter.netgeo;

import com.msp.net.geobbox.GeoBoundingBox;
import com.msp.net.geobbox.GeoBoundingBoxCalculator;
import com.msp.net.geobbox.GeoPoint;
import com.msp.net.ipanonymizer.IpAnonymizer;
import com.msp.net.ipanonymizer.IpVersion;
import com.msp.net.ipsetalgebra.Ipv4CidrSetAlgebra;
import com.msp.net.ipv4split.Ipv4Range;
import com.msp.net.ipv4split.Ipv4RangeSplitter;
import com.msp.net.ipv6subnet.Ipv6Cidr;
import com.msp.net.ipv6subnet.Ipv6CidrSubnetter;
import com.msp.net.macaddr.MacAddress;
import com.msp.net.macaddr.MacAddressParser;
import com.msp.net.macaddr.MacFormat;
import com.msp.net.portrange.PortRangeList;
import com.msp.net.portrange.PortRangeListParser;
import com.msp.net.publicsuffix.DomainParts;
import com.msp.net.publicsuffix.PublicSuffixMatcher;
import com.msp.net.punycode.PunycodeCodec;
import com.msp.net.sockaddr.ParsedSocketAddress;
import com.msp.net.sockaddr.SocketAddressParser;

import java.math.BigInteger;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

/**
 * Unified zero-dependency Facade Kit for {@code starter-network-geo} (Group G03).
 *
 * <p>Aggregates 10 pure Java 21 network, DNS, IP, socket, and geocoding single-skill modules:</p>
 * <ul>
 *     <li>IPv4 Range Splitter ({@link Ipv4RangeSplitter})</li>
 *     <li>GDPR IPv4/IPv6 Anonymizer ({@link IpAnonymizer})</li>
 *     <li>Public Suffix &amp; eTLD+1 Matcher ({@link PublicSuffixMatcher})</li>
 *     <li>RFC 3492 IDN Punycode Codec ({@link PunycodeCodec})</li>
 *     <li>WGS-84 Geo Bounding Box &amp; Haversine Calculator ({@link GeoBoundingBoxCalculator})</li>
 *     <li>IPv6 CIDR Subnetter ({@link Ipv6CidrSubnetter})</li>
 *     <li>IPv4 CIDR Set Algebra ({@link Ipv4CidrSetAlgebra})</li>
 *     <li>MAC Address &amp; OUI Parser ({@link MacAddressParser})</li>
 *     <li>Port Range List Parser ({@link PortRangeListParser})</li>
 *     <li>Socket Address Parser ({@link SocketAddressParser})</li>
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

    // --- 6. IPv6 CIDR Subnetter (Batch 2) ---

    public static Ipv6Cidr parseIpv6Cidr(String cidr) {
        return Ipv6CidrSubnetter.parseCidr(cidr);
    }

    public static boolean ipv6CidrContains(String cidr, String ipv6) {
        return Ipv6CidrSubnetter.contains(cidr, ipv6);
    }

    public static List<String> splitIpv6Cidr(String cidr, int newPrefixLength) {
        return Ipv6CidrSubnetter.splitToStrings(cidr, newPrefixLength);
    }

    public static Ipv6Cidr ipv6SubnetAt(String cidr, int newPrefixLength, BigInteger index) {
        return Ipv6CidrSubnetter.subnetAt(cidr, newPrefixLength, index);
    }

    // --- 7. IPv4 CIDR Set Algebra (Batch 2) ---

    public static List<String> coalesceIpv4Cidrs(Collection<String> cidrs) {
        return Ipv4CidrSetAlgebra.coalesce(cidrs);
    }

    public static List<String> unionIpv4Cidrs(Collection<String> left, Collection<String> right) {
        return Ipv4CidrSetAlgebra.union(left, right);
    }

    public static List<String> intersectIpv4Cidrs(Collection<String> left, Collection<String> right) {
        return Ipv4CidrSetAlgebra.intersection(left, right);
    }

    public static List<String> subtractIpv4Cidrs(Collection<String> minuend, Collection<String> subtrahend) {
        return Ipv4CidrSetAlgebra.difference(minuend, subtrahend);
    }

    // --- 8. MAC Address & OUI Parser (Batch 2) ---

    public static MacAddress parseMac(String mac) {
        return MacAddressParser.parse(mac);
    }

    public static String normalizeMac(String mac, MacFormat format) {
        return MacAddressParser.normalize(mac, format);
    }

    public static String extractMacOui(String mac) {
        return MacAddressParser.extractOui(mac);
    }

    // --- 9. Port Range List Parser (Batch 2) ---

    public static PortRangeList parsePortRanges(String spec) {
        return PortRangeListParser.parse(spec);
    }

    public static String normalizePortRanges(String spec) {
        return PortRangeListParser.normalize(spec);
    }

    public static boolean portRangeContains(String spec, int port) {
        return PortRangeListParser.contains(spec, port);
    }

    // --- 10. Safe Socket Address Parser (Batch 2) ---

    public static ParsedSocketAddress parseSocketAddress(String address) {
        return SocketAddressParser.parse(address);
    }

    public static ParsedSocketAddress parseSocketAddress(String address, int defaultPort) {
        return SocketAddressParser.parse(address, defaultPort);
    }

    public static boolean isValidSocketAddress(String address) {
        return SocketAddressParser.isValid(address);
    }
}
