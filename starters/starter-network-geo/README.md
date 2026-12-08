# 🌐 starter-network-geo

> **Network, DNS, IP, Socket & Geocoding Starter Bundle — IPv4 Range Splitter, GDPR IPv4/IPv6 Anonymizer, Public Suffix (eTLD+1) Matcher, RFC 3492 IDN Punycode Codec, and WGS-84 Geo Bounding Box Calculator**

Zero-dependency Java 21 domain starter aggregating 5 single-purpose network & geospatial modules behind the unified `NetworkGeoKit` facade.

## Included Modules
- `skill-net-ipv4-range-splitter` — Split arbitrary IPv4 `[startIp, endIp]` ranges into minimal exact CIDR lists, expand CIDRs, and check IP containment
- `skill-net-ip-anonymizer-masker` — GDPR-compliant IPv4 (`/24` default) & IPv6 (`/48` default) anonymizer/masker with RFC 5952 compression and zero-DNS offline validation
- `skill-net-domain-public-suffix-matcher` — Public Suffix & registrable root domain (`eTLD+1`) extractor supporting multi-level ccTLDs (`co.kr`, `or.kr`, `co.uk`, `com.au`, `co.jp`, etc.), wildcard/exception rules, and custom rule registration
- `skill-net-idn-punycode-rfc3492-codec` — Pure Java 21 RFC 3492 Punycode & IDNA domain encoder/decoder (`한국.kr` <-> `xn--3e0b707e.kr`, `münchen.de` <-> `xn--mnchen-3ya.de`)
- `skill-net-geo-bounding-box-calculator` — WGS-84 spherical bounding box (`minLat, maxLat, minLon, maxLon`), Haversine distance, antimeridian wrap-around & SQL split support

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
```

## Standalone JAR Extraction Guide
Each skill can also be built and dropped into any Java 21 project as a standalone zero-dependency `.jar`:
```powershell
.\gradlew.bat :modules:skill-net-ipv4-range-splitter:jar
.\gradlew.bat :modules:skill-net-ip-anonymizer-masker:jar
.\gradlew.bat :modules:skill-net-domain-public-suffix-matcher:jar
.\gradlew.bat :modules:skill-net-idn-punycode-rfc3492-codec:jar
.\gradlew.bat :modules:skill-net-geo-bounding-box-calculator:jar
```
Built JAR artifacts are placed under `modules/<skill-name>/build/libs/<skill-name>-2.0.0.jar`.
