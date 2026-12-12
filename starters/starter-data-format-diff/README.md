# 📦 starter-data-format-diff

> **Data Formats & Diff/Patch Starter Bundle — TOML v1.0.0 Parser/Writer, RFC 7396 JSON Merge Patch, RFC 6901 JSON Pointer, RFC 8785 JCS Canonicalizer, and RFC 4180 Formula-Safe CSV**

Zero-dependency Java 21 domain starter aggregating 10 single-purpose data format, diff/patch, schema inference, streaming SAX, declarative transform, canonicalization, and safe export modules behind the unified `DataFormatDiffKit` facade.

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
```
Built JAR artifacts are placed under `modules/<skill-name>/build/libs/<skill-name>-2.0.0.jar`.
