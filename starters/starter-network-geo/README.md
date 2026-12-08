# 🌐 starter-network-geo

> **Network, DNS, IP, Socket & Geocoding Starter Bundle (10 Modules) — IPv4/IPv6 CIDR, Set Algebra, GDPR IP Anonymizer, Public Suffix (eTLD+1), RFC 3492 IDN Punycode, MAC/OUI Parser, Port Range List, Safe Socket Address Parser, and WGS-84 Geo Bounding Box**

Zero-dependency Java 21 domain starter aggregating 10 single-purpose network, socket & geospatial modules behind the unified `NetworkGeoKit` facade.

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
```
Built JAR artifacts are placed under `modules/<skill-name>/build/libs/<skill-name>-2.0.0.jar`.
