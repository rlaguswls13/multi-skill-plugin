package com.msp.starter.dataformat;

import com.msp.fmt.csvwriter.CsvOptions;
import com.msp.fmt.jsonbombguard.BombGuardPolicy;
import com.msp.fmt.jsonbombguard.GuardReport;
import com.msp.fmt.jsonbombguard.JsonBombViolationException;
import com.msp.fmt.jsonbombguard.ViolationType;
import com.msp.fmt.jsondeepmerge.ArrayMergeStrategy;
import com.msp.fmt.jsondeepmerge.DeepMergeOptions;
import com.msp.fmt.jsondeepmerge.NullHandling;
import com.msp.fmt.jsondupkey.DuplicateKeyReport;
import com.msp.fmt.jsonpointer.JsonPointer;
import com.msp.fmt.jsonsax.JsonEvent;
import com.msp.fmt.jsonsax.JsonEventType;
import com.msp.fmt.jsonsax.JsonSaxHandler;
import com.msp.fmt.jsonschemagen.JsonSchemaGenerator;
import com.msp.fmt.jsontransform.TransformSpec;
import com.msp.fmt.yamljson.YamlDocumentWithComments;
import com.msp.fmt.yamlmultidoc.YamlDocument;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.io.StringReader;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;

class DataFormatDiffKitTest {

    @Test
    void parsesAndWritesTomlViaFacade() {
        String toml = """
                app = "payments"
                [http]
                port = 8443
                allowed = ["10.0.0.1", "10.0.0.2"]
                """;
        Map<String, Object> parsed = DataFormatDiffKit.parseToml(toml);
        String written = DataFormatDiffKit.writeToml(parsed);
        assertEquals(parsed, DataFormatDiffKit.parseToml(written));
    }

    @Test
    void appliesAndDiffsRfc7396MergePatchViaFacade() {
        Map<String, Object> current = new LinkedHashMap<>();
        current.put("env", "staging");
        current.put("debug", true);
        current.put("replicas", 2);

        Map<String, Object> patch = new LinkedHashMap<>();
        patch.put("env", "prod");
        patch.put("debug", null);

        Map<String, Object> next = DataFormatDiffKit.applyMergePatch(current, patch);
        assertEquals("prod", next.get("env"));
        assertFalse(next.containsKey("debug"));
        assertEquals(2, next.get("replicas"));

        Map<String, Object> generated = DataFormatDiffKit.diffMergePatch(current, next);
        assertEquals(next, DataFormatDiffKit.applyMergePatch(current, generated));
    }

    @Test
    void evaluatesSetsAndRemovesViaRfc6901PointerFacade() {
        Map<String, Object> doc = Map.of(
                "routes", List.of("/api/v1", "/api/v2"),
                "a/b", Map.of("m~n", 42)
        );

        assertEquals(Optional.of(42), DataFormatDiffKit.pointerGet(doc, "/a~1b/m~0n"));
        Object appended = DataFormatDiffKit.pointerSet(doc, "/routes/-", "/api/v3");
        assertEquals(Optional.of("/api/v3"), DataFormatDiffKit.pointerGet(appended, "/routes/2"));

        Object removed = DataFormatDiffKit.pointerRemove(appended, "/routes/0");
        assertEquals(Optional.of(List.of("/api/v2", "/api/v3")), DataFormatDiffKit.pointerGet(removed, "/routes"));
        assertEquals(List.of("a/b", "m~n"), JsonPointer.compile("/a~1b/m~0n").tokens());
    }

    @Test
    void canonicalizesJsonDeterministicallyViaJcsFacade() {
        Map<String, Object> a = new LinkedHashMap<>();
        a.put("z", -0.0);
        a.put("a", 1e20);

        Map<String, Object> b = new LinkedHashMap<>();
        b.put("a", 1e20);
        b.put("z", 0.0);

        assertEquals("{\"a\":100000000000000000000,\"z\":0}", DataFormatDiffKit.canonicalizeJson(a));
        assertArrayEquals(
                DataFormatDiffKit.canonicalizeJsonUtf8(a),
                DataFormatDiffKit.canonicalizeJsonUtf8(b));
    }

    @Test
    void writesFormulaSafeCsvAndParsesViaFacade() {
        List<List<String>> rows = List.of(
                List.of("user", "formula"),
                List.of("alice, admin", "=HYPERLINK(\"http://evil\")")
        );
        String csv = DataFormatDiffKit.writeSafeCsv(rows);
        assertTrue(csv.endsWith("\r\n"));

        List<List<String>> parsed = DataFormatDiffKit.parseCsv(csv);
        assertEquals("alice, admin", parsed.get(1).get(0));
        assertEquals("'=HYPERLINK(\"http://evil\")", parsed.get(1).get(1));

        String custom = DataFormatDiffKit.writeCsv(rows, new CsvOptions(';', "\n", false, false));
        assertEquals("=HYPERLINK(\"http://evil\")", DataFormatDiffKit.parseCsv(custom, ';').get(1).get(1));
    }

    @Test
    @SuppressWarnings("unchecked")
    void executesEndToEndConfigPatchSignAndExportPipeline() {
        // 1. Parse TOML baseline config
        Map<String, Object> baseConfig = DataFormatDiffKit.parseToml("""
                service = "order-api"
                [limits]
                rps = 100
                legacy = true
                tags = ["v1"]
                """);

        // 2. Apply RFC 7396 Merge Patch for production rollout
        Map<String, Object> limitsPatch = new LinkedHashMap<>();
        limitsPatch.put("rps", 500L);
        limitsPatch.put("legacy", null);
        Map<String, Object> rolloutPatch = Map.of("limits", limitsPatch);
        Map<String, Object> prodConfig = DataFormatDiffKit.applyMergePatch(baseConfig, rolloutPatch);

        // 3. Append tag via RFC 6901 JSON Pointer
        Map<String, Object> finalConfig = (Map<String, Object>) DataFormatDiffKit.pointerSet(
                prodConfig, "/limits/tags/-", "prod");
        assertEquals(Optional.of(500L), DataFormatDiffKit.pointerGet(finalConfig, "/limits/rps"));
        assertEquals(Optional.empty(), DataFormatDiffKit.pointerGet(finalConfig, "/limits/legacy"));

        // 4. Produce deterministic RFC 8785 JCS payload for signing
        String canonical = DataFormatDiffKit.canonicalizeJson(finalConfig);
        assertEquals("{\"limits\":{\"rps\":500,\"tags\":[\"v1\",\"prod\"]},\"service\":\"order-api\"}", canonical);

        // 5. Export audit summary safely to RFC 4180 CSV
        String csv = DataFormatDiffKit.writeSafeCsv(List.of(
                List.of("service", "rps", "note"),
                List.of(
                        String.valueOf(DataFormatDiffKit.pointerGet(finalConfig, "/service").orElse("")),
                        String.valueOf(DataFormatDiffKit.pointerGet(finalConfig, "/limits/rps").orElse("")),
                        "+approved"
                )
        ));
        List<List<String>> parsedCsv = DataFormatDiffKit.parseCsv(csv);
        assertEquals(List.of("order-api", "500", "'+approved"), parsedCsv.get(1));
    }

    // --- Batch 2 Integration Tests ---

    @Test
    void parsesJson5WithCommentsHexAndTrailingCommasViaFacade() {
        String json5 = """
                {
                  // feature toggles
                  service: 'checkout',
                  mask: 0xFF,
                  ratio: .75,
                  retries: 3.,
                  tags: ['fast', 'v2',],
                }
                """;
        Map<String, Object> parsed = DataFormatDiffKit.parseJson5Object(json5);
        assertEquals("checkout", parsed.get("service"));
        assertEquals(255L, parsed.get("mask"));
        assertEquals(0.75, parsed.get("ratio"));
        assertEquals(3.0, parsed.get("retries"));
        assertEquals(List.of("fast", "v2"), parsed.get("tags"));
    }

    @Test
    @SuppressWarnings("unchecked")
    void parsesHoconWithDottedKeysMergingAndSubstitutionsViaFacade() {
        String hocon = """
                # App config
                app.host = "localhost"
                app {
                  port = 8080
                  url = "http://"${app.host}":"${app.port}
                  env = "dev"
                  env = ${?RUNTIME_ENV}
                }
                """;
        Map<String, Object> cfg = DataFormatDiffKit.parseHocon(hocon, Map.of("RUNTIME_ENV", "staging"));
        Map<String, Object> app = (Map<String, Object>) cfg.get("app");
        assertEquals("http://localhost:8080", app.get("url"));
        assertEquals("staging", app.get("env"));
    }

    @Test
    @SuppressWarnings("unchecked")
    void infersDraft202012JsonSchemaFromMultipleSamplesViaFacade() {
        Map<String, Object> s1 = new LinkedHashMap<>();
        s1.put("id", 1);
        s1.put("score", 10);
        s1.put("note", "ok");

        Map<String, Object> s2 = new LinkedHashMap<>();
        s2.put("id", 2);
        s2.put("score", 9.5);
        s2.put("note", null);
        s2.put("extra", true);

        Map<String, Object> schema = DataFormatDiffKit.inferJsonSchema(List.of(s1, s2));
        assertEquals(JsonSchemaGenerator.DRAFT_2020_12, schema.get("$schema"));
        assertEquals(List.of("id", "score", "note"), schema.get("required"));
        Map<String, Object> props = (Map<String, Object>) schema.get("properties");
        assertEquals(Map.of("type", "number"), props.get("score"));
        assertEquals(true, ((Map<String, Object>) props.get("note")).get("nullable"));
    }

    @Test
    void streamsJsonEventsWithConstantMemoryViaFacade() throws IOException {
        String payload = "{\"events\":[{\"id\":1,\"ok\":true},{\"id\":2,\"ok\":false}]}";
        List<String> keys = new ArrayList<>();
        DataFormatDiffKit.streamJson(payload, new JsonSaxHandler() {
            @Override
            public void onKey(String key) {
                keys.add(key);
            }
        });
        assertEquals(List.of("events", "id", "ok", "id", "ok"), keys);

        List<JsonEvent> tokens = DataFormatDiffKit.tokenizeJson(new StringReader("[10, null]"));
        assertEquals(List.of(
                JsonEventType.START_ARRAY,
                JsonEventType.NUMBER,
                JsonEventType.NULL,
                JsonEventType.END_ARRAY
        ), tokens.stream().map(JsonEvent::type).toList());
    }

    @Test
    @SuppressWarnings("unchecked")
    void transformsJsonWithDeclarativeShiftDefaultRemoveSpecViaFacade() {
        Map<String, Object> raw = Map.of(
                "usr", Map.of("nm", "Kim"),
                "internal_id", "secret-123"
        );
        TransformSpec spec = TransformSpec.builder()
                .shift(Map.of(
                        "usr", Map.of("nm", "user.name"),
                        "internal_id", "user.internalId"
                ))
                .defaults(Map.of("user", Map.of("role", "MEMBER")))
                .remove(Map.of("user", Map.of("internalId", "")))
                .build();

        Map<String, Object> transformed = (Map<String, Object>) DataFormatDiffKit.transformJson(raw, spec);
        assertEquals(Map.of("name", "Kim", "role", "MEMBER"), transformed.get("user"));
    }

    @Test
    @SuppressWarnings("unchecked")
    void executesEndToEndBatch2ParseTransformInferAndCanonicalizePipeline() {
        // 1. Parse lenient JSON5 webhook payload
        Map<String, Object> event1 = DataFormatDiffKit.parseJson5Object("""
                {
                  // Webhook payload 1
                  evt_id: 'e-1',
                  amount: 100,
                  secret_trace: 'drop-me',
                }
                """);
        Map<String, Object> event2 = DataFormatDiffKit.parseJson5Object("""
                {
                  evt_id: 'e-2',
                  amount: 49.5,
                  coupon: null,
                }
                """);

        // 2. Normalize both payloads using Jolt-Lite transformer
        TransformSpec normalize = TransformSpec.builder()
                .shift(Map.of(
                        "evt_id", "event.id",
                        "amount", "event.amount",
                        "coupon", "event.coupon",
                        "secret_trace", "event.trace"
                ))
                .defaults(Map.of("event", Map.of("currency", "USD")))
                .remove(Map.of("event", Map.of("trace", "")))
                .build();

        Map<String, Object> norm1 = (Map<String, Object>) DataFormatDiffKit.transformJson(event1, normalize);
        Map<String, Object> norm2 = (Map<String, Object>) DataFormatDiffKit.transformJson(event2, normalize);

        // 3. Infer unified Draft 2020-12 JSON Schema across normalized events
        Map<String, Object> schema = DataFormatDiffKit.inferJsonSchema(List.of(norm1, norm2));
        Map<String, Object> eventProps = (Map<String, Object>) ((Map<String, Object>) ((Map<String, Object>) schema.get("properties")).get("event")).get("properties");
        assertEquals(Map.of("type", "number"), eventProps.get("amount"));
        assertEquals(Map.of("type", "string"), eventProps.get("currency"));

        // 4. Canonicalize via RFC 8785 JCS and verify streaming SAX tokenization
        String canonical = DataFormatDiffKit.canonicalizeJson(norm1);
        assertEquals("{\"event\":{\"amount\":100,\"currency\":\"USD\",\"id\":\"e-1\"}}", canonical);
        List<JsonEventType> types = new ArrayList<>();
        DataFormatDiffKit.streamJson(canonical, new JsonSaxHandler() {
            @Override
            public void onEvent(JsonEvent event) {
                types.add(event.type());
            }
        });
        assertEquals(JsonEventType.START_OBJECT, types.get(0));
        assertEquals(JsonEventType.END_OBJECT, types.get(types.size() - 1));
    }

    // --- Batch 3 Integration Tests ---

    @Test
    void deepMergesJsonWithArrayAndNullStrategiesViaFacade() {
        String base = "{\"service\":\"billing\",\"tags\":[\"v1\",\"v2\"],\"legacy\":true}";
        String override = "{\"tags\":[\"v2\",\"v3\"],\"legacy\":null}";

        String merged = DataFormatDiffKit.deepMergeJsonString(
                base, override,
                DeepMergeOptions.of(ArrayMergeStrategy.UNION_DISTINCT, NullHandling.DELETE_KEY));
        assertEquals("{\"service\":\"billing\",\"tags\":[\"v1\",\"v2\",\"v3\"]}", merged);
    }

    @Test
    void detectsDuplicateJsonKeysIncludingUnicodeEscapesViaFacade() {
        String payload = "{\"\\u0072ole\":\"USER\",\"role\":\"ADMIN\"}";
        assertTrue(DataFormatDiffKit.hasDuplicateJsonKeys(payload));

        DuplicateKeyReport report = DataFormatDiffKit.scanDuplicateJsonKeys(payload);
        assertEquals(1, report.findings().size());
        assertEquals("/role", report.findings().get(0).jsonPointer());
    }

    @Test
    void guardsAgainstJsonDepthAndSizeBombsViaFacade() {
        BombGuardPolicy strict = BombGuardPolicy.builder().maxDepth(4).maxArrayLength(3).build();
        GuardReport deepBomb = DataFormatDiffKit.inspectJsonBomb("[[[[[]]]]]", strict);
        assertFalse(deepBomb.safe());
        assertEquals(ViolationType.MAX_DEPTH_EXCEEDED, deepBomb.violations().get(0).type());

        JsonBombViolationException ex = assertThrows(
                JsonBombViolationException.class,
                () -> DataFormatDiffKit.guardAndParseJson("[1,2,3,4]", strict));
        assertEquals(ViolationType.MAX_ARRAY_LENGTH_EXCEEDED, ex.primaryViolation());
    }

    @Test
    @SuppressWarnings("unchecked")
    void splitsMultiDocYamlAndResolvesAnchorsAndMergeKeysViaFacade() {
        String stream = """
                ---
                defaults: &def
                  timeout: 30
                  retries: 2
                service:
                  <<: *def
                  retries: 5
                ---
                kind: Ingress
                hosts:
                  - api.example.com
                """;
        List<YamlDocument> docs = DataFormatDiffKit.splitAndResolveYaml(stream);
        assertEquals(2, docs.size());
        Map<String, Object> doc0 = (Map<String, Object>) docs.get(0).resolved();
        Map<String, Object> service = (Map<String, Object>) doc0.get("service");
        assertEquals(30L, service.get("timeout"));
        assertEquals(5L, service.get("retries"));

        String mergedBack = DataFormatDiffKit.mergeYamlDocuments(DataFormatDiffKit.splitYamlDocuments(stream));
        assertEquals(2, DataFormatDiffKit.splitYamlDocuments(mergedBack).size());
    }

    @Test
    void convertsYamlAndJsonBidirectionallyWithCommentPreservationViaFacade() {
        String yaml = """
                # Service config

                service: gateway # public edge
                port: 8443
                tls: true
                """;
        YamlDocumentWithComments parsed = DataFormatDiffKit.parseYamlWithComments(yaml);
        assertEquals(2, parsed.comments().size());

        String compactJson = DataFormatDiffKit.yamlToJson(yaml, false);
        assertEquals("{\"service\":\"gateway\",\"port\":8443,\"tls\":true}", compactJson);

        String backToYaml = DataFormatDiffKit.toYamlWithComments(parsed.value(), parsed.comments());
        assertTrue(backToYaml.contains("# Service config"));
        assertTrue(backToYaml.contains("service: gateway # public edge"));
        assertEquals(compactJson, DataFormatDiffKit.yamlToJson(backToYaml, false));
    }

    @Test
    @SuppressWarnings("unchecked")
    void executesEndToEndBatch3SecurityGateYamlConversionAndDeepMergePipeline() {
        // 1. Split multi-doc YAML with anchors and convert doc 0 to JSON
        String multiYaml = """
                ---
                base: &base
                  retries: 3
                  tags: [core]
                app:
                  <<: *base
                  name: ledger
                """;
        List<Object> docs = DataFormatDiffKit.parseAllYamlDocuments(multiYaml);
        Map<String, Object> resolved = (Map<String, Object>) docs.get(0);
        String resolvedJson = DataFormatDiffKit.yamlToJson(DataFormatDiffKit.toYamlWithComments(resolved, List.of()), false);

        // 2. Security gate: no duplicate keys + within bomb limits
        DataFormatDiffKit.assertNoDuplicateJsonKeys(resolvedJson);
        assertTrue(DataFormatDiffKit.inspectJsonBomb(resolvedJson, BombGuardPolicy.strict()).safe());

        // 3. Deep merge prod override with UNION_DISTINCT array strategy
        String mergedJson = DataFormatDiffKit.deepMergeJsonString(
                resolvedJson,
                "{\"app\":{\"tags\":[\"core\",\"prod\"]}}",
                DeepMergeOptions.of(ArrayMergeStrategy.UNION_DISTINCT, NullHandling.IGNORE_NULL));
        Map<String, Object> parsed = (Map<String, Object>) DataFormatDiffKit.guardAndParseJson(
                mergedJson, BombGuardPolicy.strict());
        Map<String, Object> app = (Map<String, Object>) parsed.get("app");
        assertEquals(List.of("core", "prod"), app.get("tags"));
    }

    @Test
    void batch4DataFormatSkillsThroughFacade() {
        assertEquals("<r a=\"1\" b=\"2\"><e></e></r>", DataFormatDiffKit.canonicalizeXml("<r b=\"2\" a=\"1\"><e/></r>"));
        assertEquals("ok", DataFormatDiffKit.xmlXpath("<r><v>ok</v></r>").evalString("/r/v"));
        assertEquals("r", DataFormatDiffKit.parseSafeXmlDom("<r/>").getDocumentElement().getTagName());
        assertEquals("{\"a\":\"1\"}", DataFormatDiffKit.xmlToJson("<a>1</a>"));

        String props = DataFormatDiffKit.encodeUnicodeProperties(Map.of("k", "한글"), true);
        assertEquals("한글", DataFormatDiffKit.decodeUnicodeProperties(props).get("k"));
    }

    @Test
    void batch5DataFormatSkillsThroughFacade() {
        assertEquals("{\"id\":1}", DataFormatDiffKit.csvToNdjson("id\n1", true));
        assertEquals(com.msp.fmt.tsvschema.TsvParquetSchemaInfer.ColumnType.INT64,
                DataFormatDiffKit.inferTsvSchema("id\n10\n").get(0).type());

        var card = new com.msp.fmt.vcard.VCardRfc6350Codec.VCard("Alice", "MSP", List.of(), List.of(), Map.of());
        assertEquals("Alice", DataFormatDiffKit.decodeVCard(DataFormatDiffKit.encodeVCard(card)).fullName());

        assertEquals(1, DataFormatDiffKit.parseLdif("dn: cn=a\ncn: a\n").size());
        assertEquals("Hi", DataFormatDiffKit.parseMimeEmail("Subject: S\n\nHi").parts().get(0).body());
    }

    @Test
    void batch6DataFormatSkillsThroughFacade() {
        var har = DataFormatDiffKit.analyzeHarJson(
                "{\"entries\":[{\"method\":\"GET\",\"url\":\"/a\",\"status\":200,\"time\":10,\"bodySize\":50}]}", 1);
        assertEquals(1, har.totalRequests());

        assertTrue(DataFormatDiffKit.validateOpenApiSpec(Map.of(
                "openapi", "3.0.3",
                "info", Map.of("title", "A", "version", "1.0"),
                "paths", Map.of("/a", Map.of("get", Map.of("responses", Map.of("200", Map.of()))))
        )).valid());

        assertTrue(DataFormatDiffKit.diffSwaggerPaths(
                Map.of("/a", java.util.Set.of("GET")), Map.of()).hasBreakingChanges());

        assertFalse(DataFormatDiffKit.diffGraphQlSdl("type A { id: ID! }", "type A { id: String }").isEmpty());
        assertEquals("proto3", DataFormatDiffKit.parseProto3("syntax = \"proto3\"; message M { int32 a = 1; }").syntax());
    }

    @Test
    void batch7DataFormatSkillsThroughFacade() {
        var v1 = new com.msp.fmt.avrocompat.AvroSchemaCompatChecker.RecordSchema("R", List.of(
                new com.msp.fmt.avrocompat.AvroSchemaCompatChecker.Field("id", "int", false)));
        var v2 = new com.msp.fmt.avrocompat.AvroSchemaCompatChecker.RecordSchema("R", List.of(
                new com.msp.fmt.avrocompat.AvroSchemaCompatChecker.Field("id", "long", false)));
        assertTrue(DataFormatDiffKit.checkAvroCompatibility(v1, v2,
                com.msp.fmt.avrocompat.AvroSchemaCompatChecker.Mode.BACKWARD).compatible());

        var tbl = DataFormatDiffKit.parseMarkdownTable("| A | B |\n| --- | --- |\n| 1 | 2 |");
        assertEquals("2", tbl.rows().get(0).get("B"));

        assertEquals("Title", DataFormatDiffKit.parseAsciiDoc("= Title\n== Sec").title());
        assertEquals(1, DataFormatDiffKit.parseRst("Head\n====\n.. note::\n   hi").directives().size());
        assertEquals("a\nc", DataFormatDiffKit.applyUnifiedDiff("a\nb", "@@ -1,2 +1,2 @@\n a\n-b\n+c\n"));
    }

    @Test
    void batch8DataFormatSkillsThroughFacade() {
        assertTrue(DataFormatDiffKit.diffStructuredMaps(Map.of("a", 1), Map.of("a", 2)).hasDifferences());
        assertEquals(1, DataFormatDiffKit.diffListById(List.of("1"), List.of("1", "2"), s -> s).added().size());
        assertTrue(DataFormatDiffKit.diffTableRows(
                List.of(Map.of("id", "1", "v", "a")), List.of(Map.of("id", "1", "v", "b")), "id").hasChanges());

        var fw = DataFormatDiffKit.newFixedWidthCodec(List.of(
                new com.msp.fmt.fixedwidth.FixedWidthCopybookCodec.FieldSpec("k", 4,
                        com.msp.fmt.fixedwidth.FixedWidthCopybookCodec.Align.LEFT, ' ')));
        assertEquals("AB  ", fw.format(Map.of("k", "AB")));

        assertEquals("GS", DataFormatDiffKit.tokenizeEdi("ISA*1~GS*2~",
                com.msp.fmt.edi.EdiX12EdifactTokenizer.Standard.X12).get(1).tag());
    }

    @Test
    void batch9DataFormatSkillsThroughFacade() {
        assertEquals("REF1", DataFormatDiffKit.parseSwiftMt("{4:\n:20:REF1\n-}").firstField("20").orElseThrow());
        assertEquals("KIM", DataFormatDiffKit.parseHl7V2("MSH|^~\\&|A\rPID|1||P1||KIM^A").getComponent("PID", 5, 1).orElseThrow());
        assertEquals("POINT (1 2)", DataFormatDiffKit.geoJsonToWkt("{\"type\":\"Point\",\"coordinates\":[1,2]}"));
        assertEquals(10.0, DataFormatDiffKit.svgPathBoundingBox("M 0 0 L 10 5").width(), 1e-6);
        assertEquals("color: red", DataFormatDiffKit.sanitizeCssInlineStyle(
                "color: red; bg: url(x)", java.util.Set.of("color", "bg")));
    }

    @Test
    void batch10DataFormatSkillsThroughFacade() {
        assertEquals("mailto:sec@a.io", DataFormatDiffKit.parseSecurityTxt("Contact: mailto:sec@a.io\n")
                .first("contact").orElseThrow());
        assertTrue(DataFormatDiffKit.newCycloneDxSbomBuilder().addLibrary("a", "1", "")
                .toJson("app", "1").contains("CycloneDX"));
        assertTrue(DataFormatDiffKit.newSarifReportBuilder()
                .addFinding("R1", "error", "bad", "A.java", 1).toJson("scan", "1").contains("2.1.0"));
        assertTrue(DataFormatDiffKit.parseJunitXmlReport("<testsuite name=\"S\" tests=\"1\"/>").passed());
        assertEquals(50.0, DataFormatDiffKit.parseLcovCoverage("SF:a\nLF:2\nLH:1\n").lineCoveragePercent(), 1e-6);
    }
}
