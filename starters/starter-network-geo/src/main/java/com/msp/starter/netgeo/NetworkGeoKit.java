package com.msp.starter.netgeo;

import com.msp.net.dmarc.DmarcRecord;
import com.msp.net.dmarc.DmarcRecordParser;
import com.msp.net.doh.DnsMessage;
import com.msp.net.doh.DnsRecordType;
import com.msp.net.doh.DnsWireCodec;
import com.msp.net.doh.DohWireClient;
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
import com.msp.net.spf.SpfMacroContext;
import com.msp.net.spf.SpfRecord;
import com.msp.net.spf.SpfRecordParser;
import com.msp.net.tcpprobe.AsyncTcpPortScanner;
import com.msp.net.tcpprobe.PortProbeResult;
import com.msp.net.tcpprobe.TcpPortScanReport;
import com.msp.net.tlsprobe.CertificateInfo;
import com.msp.net.tlsprobe.TlsCertExpiryProber;
import com.msp.net.tlsprobe.TlsCertProbeResult;

import javax.net.ssl.SSLPeerUnverifiedException;
import javax.net.ssl.SSLSession;
import javax.net.ssl.SSLSocketFactory;
import java.io.IOException;
import java.math.BigInteger;
import java.net.URI;
import java.security.cert.X509Certificate;
import java.time.Duration;
import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;

/**
 * Unified zero-dependency Facade Kit for {@code starter-network-geo} (Group G03).
 *
 * <p>Aggregates 15 pure Java 21 network, DNS, IP, socket, TLS, and geocoding single-skill modules:</p>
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
 *     <li>Async Virtual Thread TCP Port Scanner ({@link AsyncTcpPortScanner})</li>
 *     <li>TLS Certificate Chain &amp; Expiry D-Day Prober ({@link TlsCertExpiryProber})</li>
 *     <li>RFC 8484 DNS-over-HTTPS (DoH) Wire Client ({@link DohWireClient})</li>
 *     <li>RFC 7208 SPF Record Parser &amp; Macro Expander ({@link SpfRecordParser})</li>
 *     <li>RFC 7489 DMARC Policy Parser &amp; Validator ({@link DmarcRecordParser})</li>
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

    // --- 11. Async Virtual Thread TCP Port Scanner (Batch 3) ---

    public static PortProbeResult probeTcpPort(String host, int port, Duration timeout) {
        return AsyncTcpPortScanner.probe(host, port, timeout);
    }

    public static TcpPortScanReport scanTcpPorts(String host, Collection<Integer> ports, Duration connectTimeout) {
        return AsyncTcpPortScanner.scan(host, ports, connectTimeout);
    }

    public static CompletableFuture<TcpPortScanReport> scanTcpPortsAsync(
            String host, Collection<Integer> ports, Duration connectTimeout, int maxConcurrency) {
        return AsyncTcpPortScanner.scanAsync(host, ports, connectTimeout, maxConcurrency);
    }

    // --- 12. TLS Certificate Chain & Expiry D-Day Prober (Batch 3) ---

    public static TlsCertProbeResult probeTlsCertificate(String host, int port) throws IOException {
        return TlsCertExpiryProber.probe(host, port);
    }

    public static TlsCertProbeResult probeTlsCertificate(
            String host, int port, Duration timeout, int warningThresholdDays, SSLSocketFactory socketFactory)
            throws IOException {
        return TlsCertExpiryProber.probe(host, port, timeout, warningThresholdDays, socketFactory);
    }

    public static CertificateInfo inspectX509Certificate(X509Certificate cert, Instant now, int warningThresholdDays) {
        return TlsCertExpiryProber.inspectCertificate(cert, now, warningThresholdDays);
    }

    public static TlsCertProbeResult inspectTlsSession(
            String host, int port, SSLSession session, Instant now, int warningThresholdDays)
            throws SSLPeerUnverifiedException {
        return TlsCertExpiryProber.inspectSession(host, port, session, now, warningThresholdDays);
    }

    // --- 13. RFC 8484 DNS-over-HTTPS (DoH) Wire Client (Batch 3) ---

    public static DohWireClient dohClient(URI endpoint) {
        return DohWireClient.of(endpoint);
    }

    public static DohWireClient dohClient(URI endpoint, Duration timeout) {
        return DohWireClient.of(endpoint, timeout);
    }

    public static byte[] encodeDnsWireQuery(String domain, DnsRecordType type) {
        return DnsWireCodec.encodeQuery(domain, type);
    }

    public static DnsMessage decodeDnsWireMessage(byte[] wireData) {
        return DnsWireCodec.decode(wireData);
    }

    // --- 14. RFC 7208 SPF Record Parser & Macro Expander (Batch 3) ---

    public static SpfRecord parseSpfRecord(String txtRecord) {
        return SpfRecordParser.parse(txtRecord);
    }

    public static String expandSpfMacro(String macroString, SpfMacroContext context) {
        return SpfRecordParser.expandMacro(macroString, context);
    }

    // --- 15. RFC 7489 DMARC Policy Parser & Validator (Batch 3) ---

    public static DmarcRecord parseDmarcRecord(String txtRecord) {
        return DmarcRecordParser.parse(txtRecord);
    }

    // --- 16. RFC 6376 DKIM Record Parser (Batch 4) ---

    public static com.msp.net.dkim.DkimRecordParser.DkimRecord parseDkimRecord(String txtRecord) {
        return com.msp.net.dkim.DkimRecordParser.parse(txtRecord);
    }

    // --- 17. RFC 8659 CAA Record Evaluator (Batch 4) ---

    public static com.msp.net.caa.CaaRecordEvaluator.CaaRecord parseCaaRecord(String text) {
        return com.msp.net.caa.CaaRecordEvaluator.parse(text);
    }

    public static boolean isCaAuthorized(List<com.msp.net.caa.CaaRecordEvaluator.CaaRecord> records,
                                         String caDomain, boolean wildcard) {
        return com.msp.net.caa.CaaRecordEvaluator.isAuthorized(records, caDomain, wildcard);
    }

    // --- 18. RFC 2782 SRV Weighted Selector (Batch 4) ---

    public static Optional<com.msp.net.srv.SrvWeightedSelector.SrvRecord> selectSrvTarget(
            List<com.msp.net.srv.SrvWeightedSelector.SrvRecord> records, java.util.Random random) {
        return com.msp.net.srv.SrvWeightedSelector.selectOne(records, random);
    }

    // --- 19. Email Syntax & MX Validator (Batch 4) ---

    public static com.msp.net.emailsyntax.EmailSyntaxValidator.ValidationResult validateEmailSyntax(String email) {
        return com.msp.net.emailsyntax.EmailSyntaxValidator.validate(email);
    }

    // --- 20. HAProxy PROXY Protocol v1/v2 Codec (Batch 4) ---

    public static String encodeProxyV1(com.msp.net.proxyproto.ProxyProtocolCodec.ProxyHeader header) {
        return com.msp.net.proxyproto.ProxyProtocolCodec.encodeV1(header);
    }

    public static byte[] encodeProxyV2(com.msp.net.proxyproto.ProxyProtocolCodec.ProxyHeader header) {
        return com.msp.net.proxyproto.ProxyProtocolCodec.encodeV2(header);
    }

    public static com.msp.net.proxyproto.ProxyProtocolCodec.ProxyHeader decodeProxyV2(byte[] raw) {
        return com.msp.net.proxyproto.ProxyProtocolCodec.decodeV2(raw);
    }

    // --- 21. RFC 1928 SOCKS5 Handshake Codec (Batch 5) ---

    public static byte[] encodeSocks5Connect(String host, int port) {
        return com.msp.net.socks5.Socks5HandshakeCodec.encodeConnectRequest(host, port);
    }

    public static com.msp.net.socks5.Socks5HandshakeCodec.ConnectRequest decodeSocks5Connect(byte[] frame) {
        return com.msp.net.socks5.Socks5HandshakeCodec.decodeConnectRequest(frame);
    }

    // --- 22. STOMP 1.2 Frame Codec (Batch 5) ---

    public static byte[] encodeStompFrame(com.msp.net.stomp.StompFrameCodec.StompFrame frame) {
        return com.msp.net.stomp.StompFrameCodec.encode(frame);
    }

    public static com.msp.net.stomp.StompFrameCodec.StompFrame decodeStompFrame(byte[] raw) {
        return com.msp.net.stomp.StompFrameCodec.decode(raw);
    }

    // --- 23. Redis RESP3 Wire Codec (Batch 5) ---

    public static byte[] encodeResp3Command(String... args) {
        return com.msp.net.resp3.Resp3WireCodec.encodeCommand(args);
    }

    public static com.msp.net.resp3.Resp3WireCodec.RespValue decodeResp3(byte[] raw) {
        return com.msp.net.resp3.Resp3WireCodec.decode(raw);
    }

    // --- 24. Memcached Text Protocol Codec (Batch 5) ---

    public static byte[] encodeMemcachedSet(String key, int flags, long exptimeSec, byte[] value) {
        return com.msp.net.memcached.MemcachedTextCodec.encodeSet(key, flags, exptimeSec, value);
    }

    // --- 25. MQTT v3.1.1 Packet Codec (Batch 5) ---

    public static byte[] encodeMqttPublish(String topic, int qos, boolean retain, int packetId, byte[] payload) {
        return com.msp.net.mqtt.MqttV311PacketCodec.encodePublish(topic, qos, retain, packetId, payload);
    }

    public static com.msp.net.mqtt.MqttV311PacketCodec.PublishPacket decodeMqttPublish(byte[] packet) {
        return com.msp.net.mqtt.MqttV311PacketCodec.decodePublish(packet);
    }

    // --- 26. RFC 5424 Syslog Codec (Batch 6) ---

    public static String encodeSyslog5424(com.msp.net.syslog5424.SyslogRfc5424Codec.SyslogMessage msg) {
        return com.msp.net.syslog5424.SyslogRfc5424Codec.encode(msg);
    }

    public static com.msp.net.syslog5424.SyslogRfc5424Codec.SyslogMessage parseSyslog5424(String line) {
        return com.msp.net.syslog5424.SyslogRfc5424Codec.parse(line);
    }

    // --- 27. Bandwidth Rate Throttler (Batch 6) ---

    public static com.msp.net.bwthrottle.BandwidthRateThrottler newBandwidthThrottler(long bytesPerSecond, long burstBytes) {
        return new com.msp.net.bwthrottle.BandwidthRateThrottler(bytesPerSecond, burstBytes);
    }

    // --- 28. Generic Connection Pool (Batch 6) ---

    public static <T> com.msp.net.connpool.GenericConnectionPool<T> newConnectionPool(
            int maxTotal, Duration maxIdle, java.util.function.Supplier<T> factory,
            java.util.function.Predicate<T> validator, java.util.function.Consumer<T> destroyer) {
        return new com.msp.net.connpool.GenericConnectionPool<>(
                maxTotal, maxIdle, factory, validator, destroyer, java.time.Clock.systemUTC());
    }

    // --- 29. Keepalive Heartbeat Tracker (Batch 6) ---

    public static com.msp.net.heartbeat.KeepaliveHeartbeatTracker newHeartbeatTracker(
            java.time.Clock clock, Duration interval, int suspectMisses, int deadMisses) {
        return new com.msp.net.heartbeat.KeepaliveHeartbeatTracker(clock, interval, suspectMisses, deadMisses);
    }

    // --- 30. Geo H3-Lite Hex Grid (Batch 6) ---

    public static com.msp.net.hexgrid.GeoHexGridLite.HexCell latLonToHex(double lat, double lon, int resolution) {
        return com.msp.net.hexgrid.GeoHexGridLite.latLonToHex(lat, lon, resolution);
    }

    // --- 31. S2 Hilbert Cell Indexer (Batch 7) ---

    public static com.msp.net.s2hilbert.S2HilbertCellLite.CellId encodeHilbertCell(double lat, double lon, int level) {
        return com.msp.net.s2hilbert.S2HilbertCellLite.encode(lat, lon, level);
    }

    // --- 32. Geo Bearing & Destination Calc (Batch 7) ---

    public static com.msp.net.geobearing.GeoBearingDestinationCalc.GeoPoint geoDestination(
            double lat, double lon, double bearingDegrees, double distanceMeters) {
        return com.msp.net.geobearing.GeoBearingDestinationCalc.destination(
                new com.msp.net.geobearing.GeoBearingDestinationCalc.GeoPoint(lat, lon), bearingDegrees, distanceMeters);
    }

    // --- 33. WGS-84 Vincenty Ellipsoid Distance (Batch 7) ---

    public static double vincentyDistanceMeters(double lat1, double lon1, double lat2, double lon2) {
        return com.msp.net.vincenty.VincentyEllipsoidDistance.distanceMeters(lat1, lon1, lat2, lon2);
    }

    // --- 34. WKT Geometry Parser (Batch 7) ---

    public static com.msp.net.wkt.WktGeometryParser.Geometry parseWkt(String wkt) {
        return com.msp.net.wkt.WktGeometryParser.parse(wkt);
    }

    // --- 35. RFC 7946 GeoJSON Feature Codec (Batch 7) ---

    public static String encodeGeoJsonFeature(com.msp.net.geojson.GeoJsonFeatureCodec.Feature feature) {
        return com.msp.net.geojson.GeoJsonFeatureCodec.toGeoJson(feature);
    }

    // --- 36–40. Batch 8 Expansion ---

    public static <T> com.msp.net.geokdtree.GeoKdTreeNearestNeighbor<T> newGeoKdTree(
            List<com.msp.net.geokdtree.GeoKdTreeNearestNeighbor.GeoItem<T>> items) {
        return new com.msp.net.geokdtree.GeoKdTreeNearestNeighbor<>(items);
    }

    public static <T> com.msp.net.geortree.GeoRTreeSpatialIndex<T> newGeoRTree(int maxEntries) {
        return new com.msp.net.geortree.GeoRTreeSpatialIndex<>(maxEntries);
    }

    public static List<com.msp.net.geodp.DouglasPeuckerSimplifier.Point2D> simplifyPolyline(
            List<com.msp.net.geodp.DouglasPeuckerSimplifier.Point2D> points, double epsilon) {
        return com.msp.net.geodp.DouglasPeuckerSimplifier.simplify(points, epsilon);
    }

    public static com.msp.net.geodbscan.GeoDbscanClusterer.ClusteringResult clusterGeoDbscan(
            List<com.msp.net.geodbscan.GeoDbscanClusterer.GeoPoint> points, double epsilonMeters, int minPoints) {
        return com.msp.net.geodbscan.GeoDbscanClusterer.cluster(points, epsilonMeters, minPoints);
    }

    public static com.msp.net.geoutm.UtmWgs84Converter.UtmCoord wgs84ToUtm(double lat, double lon) {
        return com.msp.net.geoutm.UtmWgs84Converter.toUtm(lat, lon);
    }

    // --- 41–45. Batch 9 Expansion ---

    public static String encodePlusCode(double lat, double lon) {
        return com.msp.net.pluscode.PlusCodeOlcCodec.encode(lat, lon);
    }

    public static String encodeMaidenhead(double lat, double lon, int precisionChars) {
        return com.msp.net.maidenhead.MaidenheadGridCodec.encode(lat, lon, precisionChars);
    }

    public static com.msp.net.krtm.KoreaTmCoordConverter.TmCoord wgs84ToKoreaTm5186(double lat, double lon) {
        return com.msp.net.krtm.KoreaTmCoordConverter.toEpsg5186(lat, lon);
    }

    public static com.msp.net.speedeta.GpsSpeedEtaEstimator.TrackSummary analyzeGpsTrack(
            List<com.msp.net.speedeta.GpsSpeedEtaEstimator.GpsPoint> points, double maxPlausibleSpeedKmh) {
        return com.msp.net.speedeta.GpsSpeedEtaEstimator.analyzeTrack(points, maxPlausibleSpeedKmh);
    }

    public static com.msp.net.corridor.RouteCorridorMatcher.CorridorCheck checkRouteCorridor(
            List<com.msp.net.corridor.RouteCorridorMatcher.GeoPoint> route,
            com.msp.net.corridor.RouteCorridorMatcher.GeoPoint position,
            double corridorRadiusMeters) {
        return com.msp.net.corridor.RouteCorridorMatcher.check(route, position, corridorRadiusMeters);
    }

    // --- 46–50. Batch 10 Expansion (Final — 50 Modules Complete) ---

    public static java.time.ZoneId lookupOfflineTimezone(double latitude, double longitude) {
        return com.msp.net.geotz.OfflineGeoTimezoneLookup.lookup(latitude, longitude);
    }

    public static <V> com.msp.net.lpmtrie.CidrTrieLpmRouter<V> newCidrLpmRouter() {
        return new com.msp.net.lpmtrie.CidrTrieLpmRouter<>();
    }

    public static com.msp.net.ippolicy.IpAllowDenyCidrMatcher newIpAllowDenyMatcher(
            com.msp.net.ippolicy.IpAllowDenyCidrMatcher.Decision defaultDecision) {
        return new com.msp.net.ippolicy.IpAllowDenyCidrMatcher(defaultDecision);
    }

    public static com.msp.net.natmap.NatPortMappingTable newNatPortTable(
            String publicIp, int startPort, int endPort, java.time.Duration idleTimeout, java.time.Clock clock) {
        return new com.msp.net.natmap.NatPortMappingTable(publicIp, startPort, endPort, idleTimeout, clock);
    }

    public static com.msp.net.pcapread.PcapHeaderReader.PcapFile scanPcapHeaders(byte[] pcapBytes) {
        return com.msp.net.pcapread.PcapHeaderReader.scanPacketHeaders(pcapBytes);
    }
}
