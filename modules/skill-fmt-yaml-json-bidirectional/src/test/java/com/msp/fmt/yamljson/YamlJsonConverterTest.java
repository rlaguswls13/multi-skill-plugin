package com.msp.fmt.yamljson;

import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class YamlJsonConverterTest {

    @Test
    void convertsYamlToJsonPreservingTypesAndDeterministicKeyOrder() {
        String yaml = """
                service: payments
                port: 8443
                ratio: 0.75
                enabled: true
                deprecated: null
                tags:
                  - pci
                  - v2
                """;
        String compact = YamlJsonConverter.yamlToJson(yaml, false);
        assertEquals(
                "{\"service\":\"payments\",\"port\":8443,\"ratio\":0.75,\"enabled\":true,\"deprecated\":null,\"tags\":[\"pci\",\"v2\"]}",
                compact);
    }

    @Test
    void convertsJsonToYamlCleanly() {
        String json = "{\"app\":\"orders\",\"db\":{\"host\":\"localhost\",\"port\":5432},\"ports\":[80,443]}";
        String yaml = YamlJsonConverter.jsonToYaml(json);

        assertTrue(yaml.contains("app: orders"));
        assertTrue(yaml.contains("  host: localhost"));
        assertTrue(yaml.contains("  port: 5432"));
        assertEquals(json, YamlJsonConverter.yamlToJson(yaml, false));
    }

    @Test
    void roundTripsStringifiedScalarsWithoutTypeCorruption() {
        String json = "{\"boolStr\":\"true\",\"boolVal\":true,\"numStr\":\"42\",\"numVal\":42,\"nullStr\":\"null\",\"nullVal\":null,\"empty\":\"\",\"colon\":\"a: b\"}";
        String yaml = YamlJsonConverter.jsonToYaml(json);
        String roundTripped = YamlJsonConverter.yamlToJson(yaml, false);

        assertEquals(json, roundTripped);
    }

    @Test
    void extractsHeaderPreKeyAndInlineCommentsWithJsonPointerPaths() {
        String yaml = """
                # Production service configuration

                # Database connection settings
                database:
                  host: db.internal # primary writer
                  port: 5432
                """;
        YamlDocumentWithComments doc = YamlJsonConverter.parseYamlWithComments(yaml);
        assertEquals(3, doc.comments().size());
        assertEquals(new YamlComment("", "Production service configuration", false), doc.comments().get(0));
        assertEquals(new YamlComment("/database", "Database connection settings", false), doc.comments().get(1));
        assertEquals(new YamlComment("/database/host", "primary writer", true), doc.comments().get(2));
    }

    @Test
    void reattachesCommentsWhenSerializingBackToYaml() {
        String yaml = """
                # Header note

                # Core section
                core:
                  timeout: 30 # seconds
                """;
        YamlDocumentWithComments parsed = YamlJsonConverter.parseYamlWithComments(yaml);
        String regenerated = YamlJsonConverter.toYamlWithComments(parsed.value(), parsed.comments());

        assertTrue(regenerated.startsWith("# Header note\n\n"));
        assertTrue(regenerated.contains("# Core section\ncore:\n"));
        assertTrue(regenerated.contains("  timeout: 30 # seconds\n"));
        assertEquals(parsed.value(), YamlJsonConverter.parseYaml(regenerated));
    }

    @Test
    @SuppressWarnings("unchecked")
    void convertsYamlFlowCollectionsAndBlockScalarsToJson() {
        String yaml = """
                flow: {a: [1, 2], ok: false}
                script: |-
                  echo hello
                  echo world
                """;
        Map<String, Object> parsed = (Map<String, Object>) YamlJsonConverter.parseYaml(yaml);
        Map<String, Object> flow = (Map<String, Object>) parsed.get("flow");
        assertEquals(List.of(1L, 2L), flow.get("a"));
        assertEquals(Boolean.FALSE, flow.get("ok"));
        assertEquals("echo hello\necho world", parsed.get("script"));
    }

    @Test
    void rejectsMalformedJsonAndInvalidYamlIndentation() {
        assertThrows(YamlJsonException.class, () -> YamlJsonConverter.jsonToYaml("{\"a\": }"));
        assertThrows(YamlJsonException.class, () -> YamlJsonConverter.parseJson(""));
        assertThrows(YamlJsonException.class, () -> YamlJsonConverter.parseYaml("a: 1\n    bad_indent: 2"));
    }
}
