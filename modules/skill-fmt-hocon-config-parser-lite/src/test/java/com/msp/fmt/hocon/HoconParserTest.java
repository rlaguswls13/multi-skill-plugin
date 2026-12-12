package com.msp.fmt.hocon;

import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class HoconParserTest {

    @Test
    void parsesDottedPathsOptionalEqualsAndComments() {
        String hocon = """
                # Database settings
                db.host = "localhost"
                db.port : 5432
                // Object block without '='
                db {
                  pool.max = 16
                  ssl = true
                }
                """;
        Map<String, Object> cfg = HoconParser.parse(hocon);
        @SuppressWarnings("unchecked")
        Map<String, Object> db = (Map<String, Object>) cfg.get("db");
        assertEquals("localhost", db.get("host"));
        assertEquals(5432L, db.get("port"));
        assertEquals(true, db.get("ssl"));
        assertEquals(Map.of("max", 16L), db.get("pool"));
    }

    @Test
    void mergesRepeatedObjectsAndOverridesScalars() {
        String hocon = """
                service {
                  name = "v1"
                  timeout = 1000
                  tags = ["alpha", "beta"]
                }
                service.timeout = 2500
                service {
                  region = "ap-northeast-2"
                }
                """;
        Map<String, Object> cfg = HoconParser.parse(hocon);
        @SuppressWarnings("unchecked")
        Map<String, Object> svc = (Map<String, Object>) cfg.get("service");
        assertEquals("v1", svc.get("name"));
        assertEquals(2500L, svc.get("timeout"));
        assertEquals("ap-northeast-2", svc.get("region"));
        assertEquals(List.of("alpha", "beta"), svc.get("tags"));
    }

    @Test
    void resolvesRequiredAndOptionalSubstitutionsIncludingConcatenation() {
        String hocon = """
                host = "api.example.com"
                port = 8443
                base_url = "https://"${host}":"${port}"/v1"
                override_me = "default-value"
                override_me = ${?MISSING_ENV}
                optional_only = ${?DOES_NOT_EXIST}
                from_env = ${?APP_ENV}
                """;
        Map<String, Object> cfg = HoconParser.parse(hocon, Map.of("APP_ENV", "production"));
        assertEquals("https://api.example.com:8443/v1", cfg.get("base_url"));
        assertEquals("default-value", cfg.get("override_me"));
        assertFalse(cfg.containsKey("optional_only"));
        assertEquals("production", cfg.get("from_env"));
    }

    @Test
    void supportsQuotedPathSegmentsTripleQuotedStringsAndUnquotedValues() {
        String hocon = """
                "a.b".c = unquoted-val
                banner = \"\"\"line1
                line2\"\"\"
                ratio = 0.75
                nothing = null
                """;
        Map<String, Object> cfg = HoconParser.parse(hocon);
        assertEquals(Map.of("c", "unquoted-val"), cfg.get("a.b"));
        assertEquals("line1\nline2", cfg.get("banner"));
        assertEquals(0.75, cfg.get("ratio"));
        assertTrue(cfg.containsKey("nothing"));
        assertNull(cfg.get("nothing"));
    }

    @Test
    void supportsRootBracesAndOptionalArraySubstitutions() {
        String hocon = """
                {
                  primary = "node-1"
                  nodes = [${primary}, ${?SECONDARY_NODE}, "node-3"]
                }
                """;
        Map<String, Object> cfg = HoconParser.parse(hocon);
        assertEquals(List.of("node-1", "node-3"), cfg.get("nodes"));
    }

    @Test
    void throwsOnMissingRequiredSubstitutionAndCycles() {
        assertThrows(HoconParseException.class, () -> HoconParser.parse("a = ${missing.key}"));
        assertThrows(HoconParseException.class, () -> HoconParser.parse("""
                a = ${b}
                b = ${a}
                """));
    }

    @Test
    void throwsOnMalformedSyntax() {
        assertThrows(HoconParseException.class, () -> HoconParser.parse("db { host = \"unclosed"));
        assertThrows(HoconParseException.class, () -> HoconParser.parse("key_without_value"));
    }
}
