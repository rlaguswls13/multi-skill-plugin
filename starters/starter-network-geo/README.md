# 🌐 starter-network-geo

> **Network, DNS, IP, Socket, TLS & Geocoding Starter Bundle (15 Modules) — IPv4/IPv6 CIDR, Set Algebra, GDPR IP Anonymizer, Public Suffix (eTLD+1), RFC 3492 IDN Punycode, MAC/OUI Parser, Port Range List, Safe Socket Address Parser, Async Virtual Thread TCP Prober, TLS Cert Expiry D-Day Prober, RFC 8484 DoH Wire Client, RFC 7208 SPF Parser, RFC 7489 DMARC Parser, and WGS-84 Geo Bounding Box**

Zero-dependency Java 21 domain starter aggregating 15 single-purpose network, socket, TLS, DNS & geospatial modules behind the unified `NetworkGeoKit` facade.

## Included Modules
### Batch 1
- `skill-net-ipv4-range-splitter` — Split arbitrary IPv4 `[startIp, endIp]` ranges into minimal exact CIDR lists, expand CIDRs, and check IP containment
- `skill-net-ip-anonymizer-masker` — GDPR-compliant IPv4 (`/24` default) & IPv6 (`/48` default) anonymizer/masker with RFC 5952 compression and zero-DNS offline validation
- `skill-net-domain-public-suffix-matcher` — Public Suffix & registrable root domain (`eTLD+1`) extractor supporting multi-level ccTLDs (`co.kr`, `or.kr`, `co.uk`, `com.au`, `co.jp`, etc.), wildcard/exception rules, and custom rule registration
- `skill-net-idn-punycode-rfc3492-codec` — Pure Java 21 RFC 3492 Punycode & IDNA domain encoder/decoder (`한국.kr` <-> `xn--3e0b707e.kr`, `münchen.de` <-> `xn--mnchen-3ya.de`)
- `skill-net-geo-bounding-box-calculator` — WGS-84 spherical bounding box (`minLat, maxLat, minLon, maxLon`), Haversine distance, antimeridian wrap-around & SQL split support

### Batch 2
- `skill-net-ipv6-cidr-subnetter` — 128-bit `BigInteger` IPv6 CIDR parser, RFC 5952 canonical formatter, containment checker, subnet splitting (`/48` -> `/52`), and O(1) random-access `subnetAt()`
- `skill-net-ip-range-set-algebra` — IPv4 CIDR set algebra engine supporting `coalesce`, `union`, `intersection`, `difference`, `symmetricDifference`, and `complement` with minimal exact CIDR output
- `skill-net-mac-address-oui-parser` — EUI-48 / EUI-64 MAC address parser (`:`, `-`, Cisco `.`, bare hex), canonical formatting, OUI extraction, unicast/multicast & universal/local bit flags, and RFC 4291 Modified EUI-64 conversion
- `skill-net-port-range-list-parser` — TCP/UDP port specification parser (`80,443,8000-8080`) with automatic range coalescing, O(log n) containment lookup, port count, and strict `1..65535` validation
- `skill-net-socket-address-parser` — Zero-DNS safe `host:port`, `ipv4:port`, `[ipv6]:port`, and optional default-port parser validating RFC 1123 hostnames, IPv4, IPv6, and port bounds

### Batch 3
- `skill-net-tcp-port-scanner-async` — Java 21 Virtual Thread asynchronous TCP port reachability prober with bounded concurrency (`Semaphore`), sorted deterministic reports, and `CompletableFuture` async API
- `skill-net-tls-cert-expiry-prober` — TLS certificate chain & expiry D-Day prober supporting SNI, SHA-256 fingerprints, SAN extraction, live socket probing, and offline `X509Certificate` / `SSLSession` inspection
- `skill-net-dns-over-https-wire-client` — RFC 8484 DNS-over-HTTPS (DoH) binary wire client with RFC 1035 query/response encoder-decoder, compression pointer loop protection, and `POST`/`GET` `HttpClient` transport
- `skill-net-dns-spf-record-parser` — RFC 7208 SPF (`v=spf1`) TXT record parser extracting mechanisms/qualifiers/modifiers, validating the 10-DNS-lookup limit, and expanding RFC 7208 §7 macros
- `skill-net-dns-dmarc-policy-parser` — RFC 7489 DMARC (`v=DMARC1`) policy parser & validator for `p`, `sp`, `pct`, `rua`/`ruf` (with `!10m` size suffixes), `adkim`, `aspf`, `fo`, `rf`, and `ri`

## Gradle Dependency
```groovy
dependencies {
    implementation 'com.msp:starter-network-geo:2.0.0'
}
```

### JitPack
```groovy
repositories {
    maven { url 'https://jitpack.io' }
}

dependencies {
    implementation 'com.github.rlaguswls13.multi-skill-plugin:starter-network-geo:2.0.0'
}
```

## Quick Start (`NetworkGeoKit`)
```java
import com.msp.net.geobbox.GeoBoundingBox;
import com.msp.net.geobbox.GeoPoint;
import com.msp.net.ipv4split.Ipv4Range;
import com.msp.net.publicsuffix.DomainParts;
import com.msp.starter.netgeo.NetworkGeoKit;

import java.util.List;

// 1. IPv4 Range -> Minimal CIDR Blocks
List<String> cidrs = NetworkGeoKit.splitIpv4Range("192.168.1.1", "192.168.1.4");
// -> ["192.168.1.1/32", "192.168.1.2/31", "192.168.1.4/32"]
Ipv4Range range = NetworkGeoKit.expandIpv4Cidr("10.0.0.0/24");
boolean inside = NetworkGeoKit.cidrContainsIpv4("10.0.0.0/24", "10.0.0.42"); // true

// 2. GDPR IPv4 / IPv6 Anonymization
String maskedV4 = NetworkGeoKit.anonymizeIp("203.0.113.45");                     // "203.0.113.0"
String maskedV6 = NetworkGeoKit.anonymizeIp("2001:0db8:85a3:0000::8a2e:370:7334"); // "2001:db8:85a3::"

// 3. Public Suffix & eTLD+1 Extraction
DomainParts parts = NetworkGeoKit.parseDomain("api.v2.naver.co.kr");
// publicSuffix="co.kr", registrableDomain="naver.co.kr", subdomain="api.v2"

// 4. RFC 3492 IDN Punycode Encode / Decode
String ascii = NetworkGeoKit.idnToAscii("한국.kr");       // "xn--3e0b707e.kr"
String unicode = NetworkGeoKit.idnToUnicode("xn--mnchen-3ya.de"); // "münchen.de"

// 5. WGS-84 Geo Bounding Box & Haversine Distance
GeoBoundingBox box = NetworkGeoKit.boundingBox(37.5665, 126.9780, 10.0);
boolean inBox = box.contains(37.4979, 127.0276); // true (Gangnam inside 10km Seoul box)
double km = NetworkGeoKit.haversineKm(37.5665, 126.9780, 35.1796, 129.0756); // ~325.1 km

// --- Batch 2 ---

// 6. IPv6 CIDR Parsing & Subnet Splitting
List<String> v6Subs = NetworkGeoKit.splitIpv6Cidr("2001:db8:abcd::/48", 52); // 16 /52 subnets
boolean v6In = NetworkGeoKit.ipv6CidrContains("2001:db8:abcd::/48", "2001:db8:abcd:1::1"); // true

// 7. IPv4 CIDR Set Algebra (Coalesce, Union, Intersection, Difference)
List<String> coalesced = NetworkGeoKit.coalesceIpv4Cidrs(List.of("10.0.0.0/24", "10.0.1.0/24")); // ["10.0.0.0/23"]
List<String> diff = NetworkGeoKit.subtractIpv4Cidrs(List.of("10.0.0.0/24"), List.of("10.0.0.128/25")); // ["10.0.0.0/25"]

// 8. MAC Address & OUI Parsing
String oui = NetworkGeoKit.extractMacOui("001a.2b3c.4d5e"); // "00:1A:2B"
String normMac = NetworkGeoKit.normalizeMac("001a.2b3c.4d5e", MacFormat.HYPHEN_UPPER); // "00-1A-2B-3C-4D-5E"

// 9. Port Range List Coalescing & Lookup
String normPorts = NetworkGeoKit.normalizePortRanges("443, 80, 8000-8050, 8051-8080"); // "80,443,8000-8080"
boolean portAllowed = NetworkGeoKit.portRangeContains("80,443,8000-8080", 8042); // true

// 10. Safe Socket Address Parsing (Zero-DNS)
ParsedSocketAddress v6Addr = NetworkGeoKit.parseSocketAddress("[2001:db8::1]:8443");
ParsedSocketAddress withDefault = NetworkGeoKit.parseSocketAddress("redis.internal", 6379);

// --- Batch 3 ---

// 11. Async Virtual Thread TCP Port Prober
TcpPortScanReport scan = NetworkGeoKit.scanTcpPorts("127.0.0.1", List.of(80, 443, 8080), Duration.ofSeconds(2));
List<Integer> openPorts = scan.openPorts();

// 12. TLS Certificate Chain & Expiry D-Day Prober
TlsCertProbeResult tls = NetworkGeoKit.probeTlsCertificate("api.example.com", 443);
long dDay = tls.daysUntilExpiry(); // ExpiryStatus: VALID / EXPIRING_SOON / EXPIRED / NOT_YET_VALID

// 13. RFC 8484 DNS-over-HTTPS (DoH) Binary Wire Client
DohWireClient doh = NetworkGeoKit.dohClient(URI.create("https://cloudflare-dns.com/dns-query"));
DnsMessage txtResp = doh.query("example.com", DnsRecordType.TXT, DohMethod.POST);

// 14. RFC 7208 SPF Record Parser & Macro Expander
SpfRecord spf = NetworkGeoKit.parseSpfRecord("v=spf1 ip4:192.0.2.0/24 include:_spf.example.com ~all");
boolean spfOk = spf.isValid() && !spf.exceedsDnsLookupLimit(); // dnsLookupCount() == 1 (<= 10)
String expanded = NetworkGeoKit.expandSpfMacro("%{ir}.%{v}.%{d2}",
        SpfMacroContext.of("alice@sub.example.com", "192.0.2.55", "mail.sender.net"));

// 15. RFC 7489 DMARC Policy Parser & Validator
DmarcRecord dmarc = NetworkGeoKit.parseDmarcRecord("v=DMARC1; p=reject; sp=quarantine; adkim=s; rua=mailto:dmarc@example.com!10m");
boolean enforcing = dmarc.isValid() && dmarc.isEnforcing();
```

## Standalone JAR Extraction Guide
Each skill can also be built and dropped into any Java 21 project as a standalone zero-dependency `.jar`:
```powershell
.\gradlew.bat :modules:skill-net-ipv4-range-splitter:jar
.\gradlew.bat :modules:skill-net-ip-anonymizer-masker:jar
.\gradlew.bat :modules:skill-net-domain-public-suffix-matcher:jar
.\gradlew.bat :modules:skill-net-idn-punycode-rfc3492-codec:jar
.\gradlew.bat :modules:skill-net-geo-bounding-box-calculator:jar
.\gradlew.bat :modules:skill-net-ipv6-cidr-subnetter:jar
.\gradlew.bat :modules:skill-net-ip-range-set-algebra:jar
.\gradlew.bat :modules:skill-net-mac-address-oui-parser:jar
.\gradlew.bat :modules:skill-net-port-range-list-parser:jar
.\gradlew.bat :modules:skill-net-socket-address-parser:jar
.\gradlew.bat :modules:skill-net-tcp-port-scanner-async:jar
.\gradlew.bat :modules:skill-net-tls-cert-expiry-prober:jar
.\gradlew.bat :modules:skill-net-dns-over-https-wire-client:jar
.\gradlew.bat :modules:skill-net-dns-spf-record-parser:jar
.\gradlew.bat :modules:skill-net-dns-dmarc-policy-parser:jar
```
Built JAR artifacts are placed under `modules/<skill-name>/build/libs/<skill-name>-2.0.0.jar`.


---

## Batch 4 Extended Modules (16–20 — Total 20 Modules)
- `skill-net-dns-dkim-tag-parser` (`com.msp.net.dkim`) — RFC 6376 DKIM TXT record tag parser & revocation validator
- `skill-net-dns-caa-record-evaluator` (`com.msp.net.caa`) — RFC 8659 DNS CAA record parser & CA issuance policy evaluator
- `skill-net-dns-srv-weighted-selector` (`com.msp.net.srv`) — RFC 2782 DNS SRV priority/weight target selector
- `skill-net-email-mx-syntax-validator` (`com.msp.net.emailsyntax`) — RFC 5321/5322 email syntax validator, disposable filter & MX sorter
- `skill-net-proxy-protocol-v1-v2-codec` (`com.msp.net.proxyproto`) — HAProxy PROXY Protocol v1 (text) & v2 (binary) codec


---

## Batch 5 확장 모듈 (+5개 → 총 25모듈 통합)

| # | 모듈명 | 핵심 클래스 | 주요 기능 |
| :---: | --- | --- | --- |
| 21 | `skill-net-socks5-handshake-codec` | `Socks5HandshakeCodec` | RFC 1928 SOCKS5 메서드 협상 및 CONNECT 요청/응답 코덱 |
| 22 | `skill-net-stomp-frame-codec` | `StompFrameCodec` | STOMP 1.2 메시징 프레임 인코더/디코더 |
| 23 | `skill-net-redis-resp3-wire-codec` | `Resp3WireCodec` | Redis RESP2/RESP3 와이어 프로토콜 코덱 |
| 24 | `skill-net-memcached-text-protocol-codec` | `MemcachedTextCodec` | Memcached ASCII 텍스트 프로토콜 명령/응답 코덱 |
| 25 | `skill-net-mqtt-v311-packet-codec` | `MqttV311PacketCodec` | MQTT v3.1.1 CONNECT/PUBLISH/PINGREQ 패킷 코덱 |


## Batch 6 추가 모듈 (총 30개 모듈)
- `skill-net-syslog-rfc5424-codec`: RFC 5424 구조화 Syslog 인코더/파서 (`NetworkGeoKit.encodeSyslog5424()`, `parseSyslog5424()`)
- `skill-net-bandwidth-rate-throttler`: 바이트 단위 토큰 버킷 대역폭 스로틀러 (`NetworkGeoKit.newBandwidthThrottler()`)
- `skill-net-connection-pool-generic`: 헬스체크·유휴 만료·`AutoCloseable` 리스 지원 제네릭 커넥션 풀 (`NetworkGeoKit.newConnectionPool()`)
- `skill-net-keepalive-heartbeat-tracker`: 피어 하트비트 누락 기반 `ALIVE`/`SUSPECT`/`DEAD` 추적기 (`NetworkGeoKit.newHeartbeatTracker()`)
- `skill-net-geo-h3-hex-grid-lite`: 경량 육각 공간 인덱스(Hex Cell) 인코더·k-Ring 이웃 탐색 (`NetworkGeoKit.latLonToHex()`)

## Batch 7 Expansion (Modules #31–#35)
- `skill-net-geo-s2-hilbert-cell-lite`: `NetworkGeoKit.encodeHilbertCell(lat, lon, level)` — 구면 힐베르트 곡선 기반 2D 공간 셀 인덱서
- `skill-net-geo-bearing-destination-calc`: `NetworkGeoKit.geoDestination(lat, lon, bearing, dist)` — 방위각 및 거리 기반 목적지 좌표 계산기
- `skill-net-geo-vincenty-ellipsoid-dist`: `NetworkGeoKit.vincentyDistanceMeters(...)` — WGS-84 타원체 Vincenty 고정밀 측지 거리 계산기
- `skill-net-geo-wkt-geometry-parser`: `NetworkGeoKit.parseWkt(wkt)` — Well-Known Text(POINT/LINESTRING/POLYGON) 파서/라이터
- `skill-net-geo-geojson-feature-codec`: `NetworkGeoKit.encodeGeoJsonFeature(feature)` — RFC 7946 GeoJSON Feature/Collection 경량 코덱


## Batch 8 Expansion (Modules #36–#40)
- `skill-net-geo-kdtree-nearest-neighbor`: `NetworkGeoKit.newGeoKdTree(...)` — 2D 위경도 KD-Tree k-NN 고속 탐색기
- `skill-net-geo-rtree-spatial-index`: `NetworkGeoKit.newGeoRTree(...)` — 2D MBR R-Tree 공간 인덱스 및 교차/점 포함 질의
- `skill-net-geo-douglas-peucker-simplifier`: `NetworkGeoKit.simplifyPolyline(...)` — GPS 경로 Douglas-Peucker 단순화 알고리즘
- `skill-net-geo-dbscan-point-clusterer`: `NetworkGeoKit.clusterGeoDbscan(...)` — Haversine 기반 GPS DBSCAN 밀도 클러스터링
- `skill-net-geo-utm-wgs84-converter`: `NetworkGeoKit.wgs84ToUtm(...)` — WGS-84 위경도 ↔ UTM 평면 직각 좌표계 양방향 변환기

## Batch 9 Expansion (Modules #41–#45)
- `skill-net-geo-pluscode-olc-codec`: `NetworkGeoKit.encodePlusCode(lat, lon)` — Google Open Location Code (Plus Codes) 인코더/디코더
- `skill-net-geo-maidenhead-grid-codec`: `NetworkGeoKit.encodeMaidenhead(lat, lon, chars)` — Maidenhead(QTH) 지리 격자 로케이터 코덱
- `skill-net-geo-kr-tm-coord-converter`: `NetworkGeoKit.wgs84ToKoreaTm5186(lat, lon)` — 한국 중부원점(EPSG:5186) ↔ WGS-84 양방향 변환기
- `skill-net-geo-speed-eta-estimator`: `NetworkGeoKit.analyzeGpsTrack(...)` — GPS 궤적 속도·이상치 필터·ETA 예측기
- `skill-net-geo-route-corridor-matcher`: `NetworkGeoKit.checkRouteCorridor(...)` — 차량 GPS 지정 경로(Corridor) 이탈 판별기

## Batch 10 Expansion (Modules #46–#50 — 50 Modules Complete)
- `skill-net-geo-timezone-boundary-lookup`: `NetworkGeoKit.lookupOfflineTimezone(lat, lon)` — 오프라인 경계 박스 및 경도 기반 IANA 타임존 추정기
- `skill-net-cidr-trie-lpm-router`: `NetworkGeoKit.newCidrLpmRouter()` — 비트 트라이 기반 IPv4 Longest Prefix Match 라우팅 테이블
- `skill-net-ip-whitelist-cidr-matcher`: `NetworkGeoKit.newIpAllowDenyMatcher(...)` — Deny-Overrides / 최장 프리픽스 CIDR 허용/차단 정책 매처
- `skill-net-nat-port-mapping-table`: `NetworkGeoKit.newNatPortTable(...)` — 5-Tuple NAT 변환 테이블 및 유휴 타임아웃 회수 시뮬레이터
- `skill-net-packet-pcap-header-reader`: `NetworkGeoKit.scanPcapHeaders(bytes)` — libpcap 글로벌/패킷 헤더 경량 바이너리 리더
