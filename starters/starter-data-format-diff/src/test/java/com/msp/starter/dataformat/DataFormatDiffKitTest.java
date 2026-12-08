package com.msp.starter.dataformat;

import com.msp.fmt.csvwriter.CsvOptions;
import com.msp.fmt.jsonpointer.JsonPointer;
import org.junit.jupiter.api.Test;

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
}
