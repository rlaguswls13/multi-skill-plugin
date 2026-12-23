package com.msp.starter.netgeo;

import com.msp.net.dmarc.DmarcAlignmentMode;
import com.msp.net.dmarc.DmarcPolicy;
import com.msp.net.dmarc.DmarcRecord;
import com.msp.net.doh.DnsMessage;
import com.msp.net.doh.DnsQuestion;
import com.msp.net.doh.DnsRecordType;
import com.msp.net.doh.DnsResourceRecord;
import com.msp.net.doh.DnsResponseCode;
import com.msp.net.doh.DnsWireCodec;
import com.msp.net.doh.DohMethod;
import com.msp.net.doh.DohWireClient;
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
import com.msp.net.spf.SpfMacroContext;
import com.msp.net.spf.SpfQualifier;
import com.msp.net.spf.SpfRecord;
import com.msp.net.tcpprobe.PortProbeResult;
import com.msp.net.tcpprobe.PortStatus;
import com.msp.net.tcpprobe.TcpPortScanReport;
import com.msp.net.tlsprobe.CertificateInfo;
import com.msp.net.tlsprobe.ExpiryStatus;
import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.Test;

import javax.security.auth.x500.X500Principal;
import java.io.OutputStream;
import java.math.BigInteger;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.ServerSocket;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.security.Principal;
import java.security.PublicKey;
import java.security.cert.X509Certificate;
import java.time.Duration;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Collection;
import java.util.Date;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.Executors;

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

    // --- Batch 3 Integration Tests ---

    @Test
    void probesAndScansLoopbackTcpPortsViaFacade() throws Exception {
        String loopback = InetAddress.getLoopbackAddress().getHostAddress();
        try (ServerSocket server = new ServerSocket(0, 50, InetAddress.getLoopbackAddress())) {
            int openPort = server.getLocalPort();
            PortProbeResult single = NetworkGeoKit.probeTcpPort(loopback, openPort, Duration.ofSeconds(2));
            assertEquals(PortStatus.OPEN, single.status());
            assertTrue(single.isOpen());

            TcpPortScanReport report = NetworkGeoKit.scanTcpPorts(loopback, List.of(openPort), Duration.ofSeconds(2));
            assertEquals(List.of(openPort), report.openPorts());
        }
    }

    @Test
    void inspectsTlsCertificateExpiryStatusViaFacade() {
        Instant now = Instant.parse("2026-06-01T00:00:00Z");
        X509Certificate cert = new SimpleTestCert(
                "CN=api.example.com", "CN=Example CA",
                now.minus(10, ChronoUnit.DAYS), now.plus(12, ChronoUnit.DAYS)
        );

        CertificateInfo info = NetworkGeoKit.inspectX509Certificate(cert, now, 30);
        assertEquals(ExpiryStatus.EXPIRING_SOON, info.status());
        assertEquals(12L, info.daysUntilExpiry());
        assertTrue(info.isExpiringSoon());
        assertFalse(info.selfSigned());
    }

    @Test
    void queriesLocalDohServerAndParsesSpfAndDmarcPipelineViaFacade() throws Exception {
        String spfTxt = "v=spf1 ip4:198.51.100.0/24 include:_spf.example.com ~all";
        String dmarcTxt = "v=DMARC1; p=reject; sp=quarantine; adkim=s; aspf=s; rua=mailto:dmarc@example.com!10m";

        HttpServer server = HttpServer.create(new InetSocketAddress(InetAddress.getLoopbackAddress(), 0), 0);
        server.setExecutor(Executors.newVirtualThreadPerTaskExecutor());
        server.createContext("/dns-query", exchange -> {
            byte[] reqWire = exchange.getRequestBody().readAllBytes();
            DnsMessage req = NetworkGeoKit.decodeDnsWireMessage(reqWire);
            DnsQuestion q = req.questions().get(0);
            String txtPayload = q.name().startsWith("_dmarc.") ? dmarcTxt : spfTxt;
            byte[] rdata = DnsWireCodec.encodeTxtRdata(txtPayload);
            DnsResourceRecord answer = new DnsResourceRecord(q.name(), DnsRecordType.TXT.code(), 1, 300, rdata, "");
            DnsMessage resp = new DnsMessage(
                    req.transactionId(), true, 0, false, false, true, true, DnsResponseCode.NOERROR.code(),
                    req.questions(), List.of(answer), List.of(), List.of()
            );
            byte[] respWire = DnsWireCodec.encodeMessage(resp);
            exchange.getResponseHeaders().set("Content-Type", DohWireClient.DNS_MESSAGE_MEDIA_TYPE);
            exchange.sendResponseHeaders(200, respWire.length);
            try (OutputStream os = exchange.getResponseBody()) {
                os.write(respWire);
            }
        });
        server.start();

        try {
            URI endpoint = URI.create("http://127.0.0.1:" + server.getAddress().getPort() + "/dns-query");
            DohWireClient client = NetworkGeoKit.dohClient(endpoint, Duration.ofSeconds(3));

            // 1. Fetch & validate SPF TXT via DoH
            DnsMessage spfMsg = client.query("example.com", DnsRecordType.TXT, DohMethod.POST);
            assertTrue(spfMsg.isSuccess());
            SpfRecord spf = NetworkGeoKit.parseSpfRecord(spfMsg.answerData().get(0));
            assertTrue(spf.isValid());
            assertEquals(1, spf.dnsLookupCount());
            assertEquals(Optional.of(SpfQualifier.SOFTFAIL), spf.allQualifier());

            // Expand SPF macro via facade
            SpfMacroContext ctx = SpfMacroContext.of("user@mail.example.com", "198.51.100.7", "smtp.example.com");
            assertEquals("7.100.51.198.in-addr.example.com", NetworkGeoKit.expandSpfMacro("%{ir}.%{v}.%{d2}", ctx));

            // 2. Fetch & validate DMARC TXT via DoH
            DnsMessage dmarcMsg = client.query("_dmarc.example.com", DnsRecordType.TXT, DohMethod.POST);
            assertTrue(dmarcMsg.isSuccess());
            DmarcRecord dmarc = NetworkGeoKit.parseDmarcRecord(dmarcMsg.answerData().get(0));
            assertTrue(dmarc.isValid());
            assertEquals(DmarcPolicy.REJECT, dmarc.policy());
            assertEquals(DmarcPolicy.QUARANTINE, dmarc.subdomainPolicy());
            assertEquals(DmarcAlignmentMode.STRICT, dmarc.dkimAlignment());
            assertEquals(DmarcAlignmentMode.STRICT, dmarc.spfAlignment());
            assertTrue(dmarc.isEnforcing());
            assertTrue(dmarc.hasAggregateReporting());
        } finally {
            server.stop(0);
        }
    }

    private static final class SimpleTestCert extends X509Certificate {
        private final X500Principal subject;
        private final X500Principal issuer;
        private final Date notBefore;
        private final Date notAfter;

        SimpleTestCert(String subjectDn, String issuerDn, Instant notBefore, Instant notAfter) {
            this.subject = new X500Principal(subjectDn);
            this.issuer = new X500Principal(issuerDn);
            this.notBefore = Date.from(notBefore);
            this.notAfter = Date.from(notAfter);
        }

        @Override public X500Principal getSubjectX500Principal() { return subject; }
        @Override public X500Principal getIssuerX500Principal() { return issuer; }
        @Override public BigInteger getSerialNumber() { return BigInteger.ONE; }
        @Override public Date getNotBefore() { return notBefore; }
        @Override public Date getNotAfter() { return notAfter; }
        @Override public Collection<List<?>> getSubjectAlternativeNames() { return List.of(); }
        @Override public String getSigAlgName() { return "SHA256withRSA"; }
        @Override public byte[] getEncoded() { return "starter-test-cert".getBytes(StandardCharsets.UTF_8); }
        @Override public void checkValidity() {}
        @Override public void checkValidity(Date date) {}
        @Override public int getVersion() { return 3; }
        @Override public Principal getIssuerDN() { return issuer; }
        @Override public Principal getSubjectDN() { return subject; }
        @Override public byte[] getTBSCertificate() { return new byte[0]; }
        @Override public byte[] getSignature() { return new byte[0]; }
        @Override public String getSigAlgOID() { return ""; }
        @Override public byte[] getSigAlgParams() { return new byte[0]; }
        @Override public boolean[] getIssuerUniqueID() { return null; }
        @Override public boolean[] getSubjectUniqueID() { return null; }
        @Override public boolean[] getKeyUsage() { return null; }
        @Override public int getBasicConstraints() { return -1; }
        @Override public void verify(PublicKey key) {}
        @Override public void verify(PublicKey key, String sigProvider) {}
        @Override public String toString() { return subject.getName(); }
        @Override public PublicKey getPublicKey() { return null; }
        @Override public boolean hasUnsupportedCriticalExtension() { return false; }
        @Override public Set<String> getCriticalExtensionOIDs() { return Set.of(); }
        @Override public Set<String> getNonCriticalExtensionOIDs() { return Set.of(); }
        @Override public byte[] getExtensionValue(String oid) { return null; }
    }

    @Test
    void batch4NetworkSkillsThroughFacade() {
        var dkim = NetworkGeoKit.parseDkimRecord("v=DKIM1; k=rsa; p=AQAB");
        assertFalse(dkim.isRevoked());

        var caa = NetworkGeoKit.parseCaaRecord("0 issue \"letsencrypt.org\"");
        assertTrue(NetworkGeoKit.isCaAuthorized(List.of(caa), "letsencrypt.org", false));

        var srv = NetworkGeoKit.selectSrvTarget(List.of(
                new com.msp.net.srv.SrvWeightedSelector.SrvRecord(10, 50, 443, "a.local")
        ), new java.util.Random(1)).orElseThrow();
        assertEquals("a.local", srv.target());

        assertTrue(NetworkGeoKit.validateEmailSyntax("ops@example.com").valid());

        var ph = new com.msp.net.proxyproto.ProxyProtocolCodec.ProxyHeader(
                2, com.msp.net.proxyproto.ProxyProtocolCodec.Protocol.TCP4, "10.0.0.1", "10.0.0.2", 50000, 443);
        assertEquals(ph, NetworkGeoKit.decodeProxyV2(NetworkGeoKit.encodeProxyV2(ph)));
    }

    @Test
    void batch5NetworkSkillsThroughFacade() {
        var socks = NetworkGeoKit.decodeSocks5Connect(NetworkGeoKit.encodeSocks5Connect("db.local", 5432));
        assertEquals(5432, socks.port());

        var stomp = new com.msp.net.stomp.StompFrameCodec.StompFrame("SEND", java.util.Map.of("destination", "/q/a"), "ok");
        assertEquals("ok", NetworkGeoKit.decodeStompFrame(NetworkGeoKit.encodeStompFrame(stomp)).body());

        var resp = NetworkGeoKit.decodeResp3(NetworkGeoKit.encodeResp3Command("PING"));
        assertInstanceOf(com.msp.net.resp3.Resp3WireCodec.RespArray.class, resp);

        assertTrue(new String(NetworkGeoKit.encodeMemcachedSet("k", 0, 10, "v".getBytes())).startsWith("set k "));

        var mqtt = NetworkGeoKit.decodeMqttPublish(NetworkGeoKit.encodeMqttPublish("t/1", 1, false, 7, "hi".getBytes()));
        assertEquals("t/1", mqtt.topic());
    }

    @Test
    void batch6NetworkSkillsThroughFacade() {
        var sys = NetworkGeoKit.parseSyslog5424("<34>1 2026-01-01T00:00:00Z h a - - - ok");
        assertEquals("ok", sys.message());

        var bw = NetworkGeoKit.newBandwidthThrottler(1000, 500);
        assertTrue(bw.tryAcquire(500));

        try (var pool = NetworkGeoKit.newConnectionPool(2, Duration.ofMinutes(1), () -> "c", c -> true, c -> {})) {
            try (var lease = pool.borrow()) {
                assertEquals("c", lease.get());
            }
        }

        var hb = NetworkGeoKit.newHeartbeatTracker(java.time.Clock.systemUTC(), Duration.ofSeconds(5), 1, 2);
        hb.recordHeartbeat("p1");
        assertEquals(com.msp.net.heartbeat.KeepaliveHeartbeatTracker.PeerStatus.ALIVE, hb.inspect("p1").status());

        var hex = NetworkGeoKit.latLonToHex(37.5665, 126.9780, 6);
        assertEquals(6, com.msp.net.hexgrid.GeoHexGridLite.neighbors(hex).size());
    }

    @Test
    void batch7NetworkGeoSkillsThroughFacade() {
        var cell = NetworkGeoKit.encodeHilbertCell(37.5665, 126.9780, 10);
        assertEquals(10, cell.level());

        var dest = NetworkGeoKit.geoDestination(0.0, 0.0, 0.0, 111_195.0);
        assertEquals(1.0, dest.latitude(), 0.02);

        double dist = NetworkGeoKit.vincentyDistanceMeters(37.5665, 126.9780, 35.1796, 129.0756);
        assertTrue(dist > 320_000.0 && dist < 330_000.0);

        var geom = NetworkGeoKit.parseWkt("POINT (126.978 37.5665)");
        assertEquals("POINT (126.978 37.5665)", geom.toWkt());

        String geoJson = NetworkGeoKit.encodeGeoJsonFeature(
                com.msp.net.geojson.GeoJsonFeatureCodec.Feature.point("p1", 126.978, 37.5665, java.util.Map.of("city", "Seoul")));
        assertTrue(geoJson.contains("\"city\":\"Seoul\""));
    }

    @Test
    void batch8NetworkGeoSkillsThroughFacade() {
        var kd = NetworkGeoKit.newGeoKdTree(List.of(
                new com.msp.net.geokdtree.GeoKdTreeNearestNeighbor.GeoItem<>(37.5665, 126.978, "Seoul")));
        assertEquals("Seoul", kd.nearest(37.56, 126.98).orElseThrow().item().payload());

        var rt = NetworkGeoKit.<String>newGeoRTree(4);
        rt.insert(new com.msp.net.geortree.GeoRTreeSpatialIndex.BBox(0, 0, 10, 10), "A");
        assertEquals(1, rt.queryPoint(5, 5).size());

        var simp = NetworkGeoKit.simplifyPolyline(List.of(
                new com.msp.net.geodp.DouglasPeuckerSimplifier.Point2D(0, 0),
                new com.msp.net.geodp.DouglasPeuckerSimplifier.Point2D(5, 0.01),
                new com.msp.net.geodp.DouglasPeuckerSimplifier.Point2D(10, 0)), 0.1);
        assertEquals(2, simp.size());

        var db = NetworkGeoKit.clusterGeoDbscan(List.of(
                new com.msp.net.geodbscan.GeoDbscanClusterer.GeoPoint("1", 37.5665, 126.9780),
                new com.msp.net.geodbscan.GeoDbscanClusterer.GeoPoint("2", 37.5666, 126.9781)), 500, 2);
        assertEquals(1, db.clusters().size());

        var utm = NetworkGeoKit.wgs84ToUtm(37.5665, 126.9780);
        assertEquals(52, utm.zone());
    }

    @Test
    void batch9GeoSkillsThroughFacade() {
        assertEquals(11, NetworkGeoKit.encodePlusCode(37.5665, 126.9780).length());
        assertEquals("PM37ln", NetworkGeoKit.encodeMaidenhead(37.5665, 126.9780, 6));
        assertEquals(200_000.0, NetworkGeoKit.wgs84ToKoreaTm5186(38.0, 127.0).eastingX(), 1e-4);
        var now = java.time.Instant.parse("2026-12-01T00:00:00Z");
        assertTrue(NetworkGeoKit.analyzeGpsTrack(List.of(
                new com.msp.net.speedeta.GpsSpeedEtaEstimator.GpsPoint(37.5, 127.0, now),
                new com.msp.net.speedeta.GpsSpeedEtaEstimator.GpsPoint(37.509, 127.0, now.plusSeconds(60))), 200.0)
                .averageSpeedKmh() > 40.0);
        assertTrue(NetworkGeoKit.checkRouteCorridor(
                List.of(new com.msp.net.corridor.RouteCorridorMatcher.GeoPoint(37.5, 127.0),
                        new com.msp.net.corridor.RouteCorridorMatcher.GeoPoint(37.5, 127.02)),
                new com.msp.net.corridor.RouteCorridorMatcher.GeoPoint(37.5001, 127.01), 50.0).insideCorridor());
    }

    @Test
    void batch10NetworkGeoSkillsThroughFacade() {
        assertEquals(java.time.ZoneId.of("Asia/Seoul"), NetworkGeoKit.lookupOfflineTimezone(37.5665, 126.9780));
        var lpm = NetworkGeoKit.<String>newCidrLpmRouter();
        lpm.addRoute("10.0.0.0/8", "corp");
        assertEquals("corp", lpm.lookup("10.1.2.3").orElseThrow());

        var policy = NetworkGeoKit.newIpAllowDenyMatcher(com.msp.net.ippolicy.IpAllowDenyCidrMatcher.Decision.DENY)
                .allow("10.0.0.0/24");
        assertEquals(com.msp.net.ippolicy.IpAllowDenyCidrMatcher.Decision.ALLOW, policy.evaluateDenyOverrides("10.0.0.5"));

        var nat = NetworkGeoKit.newNatPortTable("203.0.113.1", 40000, 40010,
                java.time.Duration.ofMinutes(1), java.time.Clock.systemUTC());
        var b = nat.translateOutbound(new com.msp.net.natmap.NatPortMappingTable.FiveTuple("TCP", "10.0.0.1", 1234, "1.1.1.1", 80));
        assertTrue(nat.translateInbound(b.publicPort()).isPresent());

        java.nio.ByteBuffer pcap = java.nio.ByteBuffer.allocate(24).order(java.nio.ByteOrder.LITTLE_ENDIAN);
        pcap.putInt(com.msp.net.pcapread.PcapHeaderReader.MAGIC_LE_MICRO);
        pcap.putShort((short) 2).putShort((short) 4).putInt(0).putInt(0).putInt(65535).putInt(1);
        assertEquals(1, NetworkGeoKit.scanPcapHeaders(pcap.array()).globalHeader().linkType());
    }
}
