package com.msp.starter.dataformat;

import com.msp.fmt.csvwriter.CsvOptions;
import com.msp.fmt.jsonpointer.JsonPointer;
import com.msp.fmt.jsonsax.JsonEvent;
import com.msp.fmt.jsonsax.JsonEventType;
import com.msp.fmt.jsonsax.JsonSaxHandler;
import com.msp.fmt.jsonschemagen.JsonSchemaGenerator;
import com.msp.fmt.jsontransform.TransformSpec;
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
}
