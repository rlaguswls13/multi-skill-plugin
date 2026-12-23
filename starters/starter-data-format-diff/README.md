# 📦 starter-data-format-diff

> **Data Formats & Diff/Patch Starter Bundle — TOML v1.0.0 Parser/Writer, RFC 7396 JSON Merge Patch, RFC 6901 JSON Pointer, RFC 8785 JCS Canonicalizer, and RFC 4180 Formula-Safe CSV**

Zero-dependency Java 21 domain starter aggregating 15 single-purpose data format, diff/patch, schema inference, streaming SAX, declarative transform, security guard, YAML multi-doc/bidirectional conversion, canonicalization, and safe export modules behind the unified `DataFormatDiffKit` facade.

## Included Modules

### Batch 1
- `skill-fmt-toml-v1-parser-writer` — TOML v1.0.0 core parser & writer (`[section]` tables, dotted keys, basic/literal strings, dec/hex/oct/bin ints, floats, booleans, arrays, comments)
- `skill-fmt-json-merge-patch-rfc7396` — RFC 7396 JSON Merge Patch applier & minimal patch generator over nested `Map`/`List` trees
- `skill-fmt-json-pointer-rfc6901-engine` — RFC 6901 JSON Pointer (`/a/0/b~1c`, `~0`/`~1` escaping) immutable lookup, set (including `/-` append), and remove engine
- `skill-fmt-json-canonical-jcs-rfc8785` — RFC 8785 JSON Canonicalization Scheme (JCS) deterministic serializer with UTF-16 key sorting and ECMAScript number formatting for cryptographic signing
- `skill-fmt-csv-rfc4180-strict-writer` — RFC 4180 strict CSV writer & parser with OWASP formula-injection neutralization (`=`, `+`, `-`, `@`, `\t`, `\r` prefix guard)

### Batch 2
- `skill-fmt-json5-lenient-parser` — JSON5 / JSONC lenient parser (`//` & `/* */` comments, trailing commas, single-quoted strings, unquoted identifier keys, hex numbers, `.5`/`5.` decimals)
- `skill-fmt-hocon-config-parser-lite` — Lightbend HOCON-lite config parser (dotted path keys, optional `=`/`:`, `#`/`//` comments, object merging, `${var}` / `${?optional}` substitution)
- `skill-fmt-json-schema-generator-sample` — Draft 2020-12 JSON Schema generator inferred from single or multiple sample `Map`/`List` documents (`type`, `properties`, `required`, `nullable`, `items`)
- `skill-fmt-json-streaming-sax-parser` — Event-driven O(1)-memory streaming JSON SAX/pull tokenizer over `java.io.Reader` without DOM allocation
- `skill-fmt-json-transformer-jolt-lite` — Declarative spec-based Jolt-lite JSON transformer (`shift`, `default`, `remove`) over nested `Map`/`List` structures

### Batch 3
- `skill-fmt-json-deep-merge-strategy` — Strategy-based JSON deep merger (`ArrayMergeStrategy`: `REPLACE`, `CONCAT`, `UNION_DISTINCT`, `MERGE_BY_INDEX`; `NullHandling`: `OVERWRITE`, `IGNORE_NULL`, `DELETE_KEY`)
- `skill-fmt-json-duplicate-key-detector` — Security-focused streaming lexical/structural JSON duplicate key detector with RFC 6901 JSON Pointer, line/column offsets, unicode-escape collision detection, and conflicting value snippets
- `skill-fmt-json-depth-size-bomb-guard` — Configurable JSON bomb defense parser enforcing `maxDepth`, `maxTotalKeys`, `maxStringLength`, `maxArrayLength`, and `maxInputBytes` before/during parsing
- `skill-fmt-yaml-multi-doc-splitter` — YAML `---`/`...` multi-document splitter, merger, and document-scoped anchor (`&name`), alias (`*name`), and merge-key (`<<: *alias`) resolver
- `skill-fmt-yaml-json-bidirectional` — Lightweight bidirectional YAML ↔ JSON converter preserving primitive types, deterministic `LinkedHashMap` ordering, and comment extraction/re-attachment metadata

## Gradle Dependency
```groovy
dependencies {
    implementation 'com.msp:starter-data-format-diff:2.0.0'
}
```

### JitPack
```groovy
repositories {
    maven { url 'https://jitpack.io' }
}

dependencies {
    implementation 'com.github.rlaguswls13.multi-skill-plugin:starter-data-format-diff:2.0.0'
}
```

## Quick Start (`DataFormatDiffKit`)
```java
import com.msp.starter.dataformat.DataFormatDiffKit;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

// 1. Parse & Write TOML v1.0.0
Map<String, Object> config = DataFormatDiffKit.parseToml("""
        service = "billing"
        [database]
        host = "db.internal"
        port = 5432
        """);
String tomlOut = DataFormatDiffKit.writeToml(config);

// 2. RFC 7396 JSON Merge Patch (apply & minimal diff)
Map<String, Object> patch = new LinkedHashMap<>();
patch.put("service", "billing-v2");
patch.put("legacy", null); // deletes key if present
Map<String, Object> updated = DataFormatDiffKit.applyMergePatch(config, patch);
Map<String, Object> minimalDiff = DataFormatDiffKit.diffMergePatch(config, updated);

// 3. RFC 6901 JSON Pointer (get / set / remove)
var port = DataFormatDiffKit.pointerGet(updated, "/database/port"); // Optional[5432]
Object patched = DataFormatDiffKit.pointerSet(updated, "/database/port", 5433L);

// 4. RFC 8785 JCS Deterministic Canonical JSON (for HMAC / Ed25519 / RSA signing)
String canonicalJson = DataFormatDiffKit.canonicalizeJson(patched);
byte[] bytesToSign = DataFormatDiffKit.canonicalizeJsonUtf8(patched);

// 5. RFC 4180 Formula-Safe CSV Export & Parse
String safeCsv = DataFormatDiffKit.writeSafeCsv(List.of(
        List.of("account", "memo"),
        List.of("acme, inc.", "=CMD|' /C calc'!A0") // neutralized to '=CMD|...
));
List<List<String>> rows = DataFormatDiffKit.parseCsv(safeCsv);

// 6. JSON5 / JSONC Lenient Parser (Batch 2)
Map<String, Object> json5 = DataFormatDiffKit.parseJson5Object("""
        {
          // lenient config
          service: 'checkout',
          mask: 0xFF,
          ratio: .5,
        }
        """);

// 7. HOCON-Lite Config Parser (Batch 2)
Map<String, Object> hocon = DataFormatDiffKit.parseHocon("""
        db.host = "localhost"
        db { port = 5432, url = "jdbc:postgresql://"${db.host}":"${db.port} }
        env = ${?APP_ENV}
        """, Map.of("APP_ENV", "prod"));

// 8. Draft 2020-12 JSON Schema Generator from Samples (Batch 2)
Map<String, Object> schema = DataFormatDiffKit.inferJsonSchema(List.of(
        Map.of("id", 1, "price", 10),
        Map.of("id", 2, "price", 12.5, "coupon", "VIP")
));

// 9. O(1)-Memory Streaming JSON SAX / Pull Parser (Batch 2)
DataFormatDiffKit.streamJson("{\"events\":[1,2,3]}", new com.msp.fmt.jsonsax.JsonSaxHandler() {
    @Override public void onNumber(String rawNumber) { /* process without DOM */ }
});

// 10. Jolt-Lite Declarative JSON Transformer (Batch 2)
var spec = com.msp.fmt.jsontransform.TransformSpec.builder()
        .shift(Map.of("raw_id", "order.id"))
        .defaults(Map.of("order", Map.of("currency", "USD")))
        .remove(Map.of("debug", ""))
        .build();
Object transformed = DataFormatDiffKit.transformJson(Map.of("raw_id", "ord-1"), spec);

// 11. Strategy-Based JSON Deep Merger (Batch 3)
String merged = DataFormatDiffKit.deepMergeJsonString(
        "{\"tags\":[\"v1\",\"v2\"],\"legacy\":true}",
        "{\"tags\":[\"v2\",\"v3\"],\"legacy\":null}",
        com.msp.fmt.jsondeepmerge.DeepMergeOptions.of(
                com.msp.fmt.jsondeepmerge.ArrayMergeStrategy.UNION_DISTINCT,
                com.msp.fmt.jsondeepmerge.NullHandling.DELETE_KEY));

// 12. JSON Duplicate Key Detector (Batch 3)
var dupReport = DataFormatDiffKit.scanDuplicateJsonKeys("{\"\\u0072ole\":\"USER\",\"role\":\"ADMIN\"}");
// dupReport.hasDuplicates() == true, pointer == "/role"

// 13. JSON Depth & Size Bomb Guard (Batch 3)
var policy = com.msp.fmt.jsonbombguard.BombGuardPolicy.strict();
var guardReport = DataFormatDiffKit.inspectJsonBomb("[[[[[]]]]]", policy);
Object safeParsed = DataFormatDiffKit.guardAndParseJson("{\"ok\":true}", policy);

// 14. YAML Multi-Document Splitter & Anchor Resolver (Batch 3)
var yamlDocs = DataFormatDiffKit.splitAndResolveYaml("""
        ---
        defaults: &def
          retries: 3
        service:
          <<: *def
          name: billing
        ---
        kind: Service
        """);

// 15. Bidirectional YAML <-> JSON Converter with Comment Preservation (Batch 3)
var yamlWithComments = DataFormatDiffKit.parseYamlWithComments("# Header\n\nservice: gateway # edge\n");
String jsonOut = DataFormatDiffKit.yamlToJson("service: gateway\nport: 8443\n", false);
String yamlRestored = DataFormatDiffKit.toYamlWithComments(yamlWithComments.value(), yamlWithComments.comments());
```

## Standalone JAR Extraction Guide
Each skill can also be built and dropped into any Java 21 project as a standalone zero-dependency `.jar`:
```powershell
# Batch 1
.\gradlew.bat :modules:skill-fmt-toml-v1-parser-writer:jar
.\gradlew.bat :modules:skill-fmt-json-merge-patch-rfc7396:jar
.\gradlew.bat :modules:skill-fmt-json-pointer-rfc6901-engine:jar
.\gradlew.bat :modules:skill-fmt-json-canonical-jcs-rfc8785:jar
.\gradlew.bat :modules:skill-fmt-csv-rfc4180-strict-writer:jar

# Batch 2
.\gradlew.bat :modules:skill-fmt-json5-lenient-parser:jar
.\gradlew.bat :modules:skill-fmt-hocon-config-parser-lite:jar
.\gradlew.bat :modules:skill-fmt-json-schema-generator-sample:jar
.\gradlew.bat :modules:skill-fmt-json-streaming-sax-parser:jar
.\gradlew.bat :modules:skill-fmt-json-transformer-jolt-lite:jar

# Batch 3
.\gradlew.bat :modules:skill-fmt-json-deep-merge-strategy:jar
.\gradlew.bat :modules:skill-fmt-json-duplicate-key-detector:jar
.\gradlew.bat :modules:skill-fmt-json-depth-size-bomb-guard:jar
.\gradlew.bat :modules:skill-fmt-yaml-multi-doc-splitter:jar
.\gradlew.bat :modules:skill-fmt-yaml-json-bidirectional:jar
```
Built JAR artifacts are placed under `modules/<skill-name>/build/libs/<skill-name>-2.0.0.jar`.


---

## Batch 4 Extended Modules (16–20 — Total 20 Modules)
- `skill-fmt-xml-canonical-c14n-lite` (`com.msp.fmt.xmlc14n`) — Lightweight W3C XML C14N canonicalizer (XXE-safe)
- `skill-fmt-xml-xpath-lite-evaluator` (`com.msp.fmt.xmlxpath`) — XXE-safe XPath 1.0 evaluator (`evalString`, `evalTextList`, `evalBoolean`, `evalNumber`)
- `skill-fmt-xml-xxe-safe-factory` (`com.msp.fmt.xmlxxe`) — OWASP XXE-hardened DOM/SAX/StAX/Transformer factory
- `skill-fmt-xml-to-json-converter` (`com.msp.fmt.xmltojson`) — Deterministic XML to Map/JSON converter (`@attr`, array promotion)
- `skill-fmt-properties-unicode-escaped` (`com.msp.fmt.propsunicode`) — Ordered `.properties` `\uXXXX` Unicode escape codec


---

## Batch 5 확장 모듈 (+5개 → 총 25모듈 통합)

| # | 모듈명 | 핵심 클래스 | 주요 기능 |
| :---: | --- | --- | --- |
| 21 | `skill-fmt-csv-to-json-ndjson-mapper` | `CsvToNdjsonMapper` | RFC 4180 CSV → JSON 배열/NDJSON 타입 추론 매퍼 |
| 22 | `skill-fmt-tsv-parquet-schema-lite` | `TsvParquetSchemaInfer` | TSV 컬럼 타입 및 Parquet-Lite 메시지 스키마 DDL 추론기 |
| 23 | `skill-fmt-vcard-rfc6350-codec` | `VCardRfc6350Codec` | RFC 6350 vCard 4.0 연락처 인코더/디코더 |
| 24 | `skill-fmt-ldif-ldap-entry-codec` | `LdifEntryCodec` | RFC 2849 LDIF LDAP 엔트리(Base64/폴딩) 코덱 |
| 25 | `skill-fmt-multipart-mime-email-parser` | `MultipartMimeEmailParser` | RFC 2046 멀티파트 MIME 이메일 헤더·파트 파서 |


## Batch 6 추가 모듈 (총 30개 모듈)
- `skill-fmt-har-archive-analyzer`: HAR 1.2 HTTP 아카이브 상태/지연/전송량 분석기 (`DataFormatDiffKit.analyzeHarJson()`)
- `skill-fmt-openapi-spec-lite-validator`: OpenAPI 3.x 구조·경로·`operationId` 경량 검증기 (`DataFormatDiffKit.validateOpenApiSpec()`)
- `skill-fmt-swagger-path-diff-checker`: Swagger/OpenAPI 엔드포인트 파괴적 변경 Diff 검사기 (`DataFormatDiffKit.diffSwaggerPaths()`)
- `skill-fmt-graphql-sdl-schema-diff`: GraphQL SDL 타입/필드 파괴적 변경 감지기 (`DataFormatDiffKit.diffGraphQlSdl()`)
- `skill-fmt-protobuf-proto3-parser-lite`: Proto3 `.proto` 스키마·메시지·필드 디스크립터 파서 (`DataFormatDiffKit.parseProto3()`)

## Batch 7 Expansion (Modules #31–#35)
- `skill-fmt-avro-schema-compat-checker`: `DataFormatDiffKit.checkAvroCompatibility(...)` — Avro 스키마 Backward/Forward/Full 호환성 검증기
- `skill-fmt-markdown-table-parser`: `DataFormatDiffKit.parseMarkdownTable(md)` — GFM Markdown 표 → 구조화 레코드 리스트 파서
- `skill-fmt-asciidoc-header-toc-parser`: `DataFormatDiffKit.parseAsciiDoc(adoc)` — AsciiDoc 헤더·섹션 트리·코드블록 추출기
- `skill-fmt-rst-directive-parser-lite`: `DataFormatDiffKit.parseRst(rst)` — reStructuredText 섹션·지시어 경량 파서
- `skill-fmt-unified-diff-patch-applier`: `DataFormatDiffKit.applyUnifiedDiff(orig, diff)` — GNU Unified Diff 파싱·검증·적용 엔진


## Batch 8 Expansion (Modules #36–#40)
- `skill-fmt-structured-map-diff-report`: `DataFormatDiffKit.diffStructuredMaps(...)` — 중첩 Map Added/Removed/Changed 경로 리포터
- `skill-fmt-list-lcs-reorder-diff`: `DataFormatDiffKit.diffListById(...)` — ID 기반 리스트 추가/삭제/수정/이동(Reorder) Diff 엔진
- `skill-fmt-table-row-key-diff-engine`: `DataFormatDiffKit.diffTableRows(...)` — PK 기준 테이블/CSV 행 단위 Diff 비교기
- `skill-fmt-fixed-width-cobol-copybook`: `DataFormatDiffKit.newFixedWidthCodec(...)` — 고정폭 전문(은행/카드/COBOL) 파서·포맷터
- `skill-fmt-edi-x12-edifact-tokenizer`: `DataFormatDiffKit.tokenizeEdi(...)` — EDI X12 / EDIFACT 세그먼트·엘리먼트 토크나이저

## Batch 9 Expansion (Modules #41–#45)
- `skill-fmt-swift-mt-message-parser`: `DataFormatDiffKit.parseSwiftMt(raw)` — 금융 SWIFT MT(103/940) 블록·태그 파서
- `skill-fmt-hl7-v2-pipe-message-parser`: `DataFormatDiffKit.parseHl7V2(raw)` — 의료 HL7 v2.x 파이프(`|^~\&`) 세그먼트·필드 파서
- `skill-fmt-geojson-to-wkt-converter`: `DataFormatDiffKit.geoJsonToWkt(...)` / `wktToGeoJson(...)` — GeoJSON ↔ WKT 양방향 지오메트리 변환기
- `skill-fmt-svg-path-command-parser`: `DataFormatDiffKit.svgPathBoundingBox(d)` — SVG `<path d>` 명령어 파서 및 바운딩 박스 계산기
- `skill-fmt-css-inline-style-parser`: `DataFormatDiffKit.sanitizeCssInlineStyle(...)` — CSS 인라인 스타일 파서·정규화 및 위험 속성 새니타이저

## Batch 10 Expansion (Modules #46–#50 — 50 Modules Complete)
- `skill-fmt-robots-humans-security-txt`: `DataFormatDiffKit.parseSecurityTxt(content)` — robots.txt/humans.txt/RFC 9116 security.txt 파서·포매터·검증기
- `skill-fmt-sbom-cyclonedx-lite-builder`: `DataFormatDiffKit.newCycloneDxSbomBuilder()` — CycloneDX 1.5 JSON SBOM 경량 빌더
- `skill-fmt-sarif-report-builder`: `DataFormatDiffKit.newSarifReportBuilder()` — SARIF v2.1.0 정적 분석 리포트 JSON 빌더
- `skill-fmt-junit-xml-report-parser`: `DataFormatDiffKit.parseJunitXmlReport(xml)` — XXE 차단 JUnit XML 테스트 리포트 파서
- `skill-fmt-lcov-jacoco-coverage-parser`: `DataFormatDiffKit.parseLcovCoverage(lcov)` — LCOV / JaCoCo XML 코드 커버리지 파서
