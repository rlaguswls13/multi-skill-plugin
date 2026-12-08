package com.msp.fmt.toml;

import org.junit.jupiter.api.Test;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class TomlParserWriterTest {

    @Test
    @SuppressWarnings("unchecked")
    void parsesTablesDottedKeysAndComments() {
        String toml = """
                # Global configuration
                title = "API Gateway"
                enabled = true

                [server]
                host = "127.0.0.1" # inline comment
                port = 8080
                tls.enabled = false
                tls.cert = 'C:\\certs\\server.pem'
                """;

        Map<String, Object> parsed = TomlParser.parse(toml);
        assertEquals("API Gateway", parsed.get("title"));
        assertEquals(Boolean.TRUE, parsed.get("enabled"));

        Map<String, Object> server = (Map<String, Object>) parsed.get("server");
        assertEquals("127.0.0.1", server.get("host"));
        assertEquals(8080L, server.get("port"));

        Map<String, Object> tls = (Map<String, Object>) server.get("tls");
        assertEquals(Boolean.FALSE, tls.get("enabled"));
        assertEquals("C:\\certs\\server.pem", tls.get("cert"));
    }

    @Test
    void parsesBasicStringEscapesAndLiteralStrings() {
        String toml = """
                basic = "hello\\nworld\\t\\"quoted\\"\\u0041"
                literal = 'no\\nescapes\\there'
                """;

        Map<String, Object> parsed = TomlParser.parse(toml);
        assertEquals("hello\nworld\t\"quoted\"A", parsed.get("basic"));
        assertEquals("no\\nescapes\\there", parsed.get("literal"));
    }

    @Test
    void parsesIntegersFloatsAndSpecialNumbers() {
        String toml = """
                dec = 1_000_000
                neg = -42
                hex = 0xdead_beef
                oct = 0o755
                bin = 0b1101_0110
                pi = 3.141_59
                sci = 6.022e23
                pos_inf = inf
                neg_inf = -inf
                not_num = nan
                """;

        Map<String, Object> parsed = TomlParser.parse(toml);
        assertEquals(1_000_000L, parsed.get("dec"));
        assertEquals(-42L, parsed.get("neg"));
        assertEquals(0xdeadbeefL, parsed.get("hex"));
        assertEquals(0755L, parsed.get("oct"));
        assertEquals(0b11010110L, parsed.get("bin"));
        assertEquals(3.14159, (Double) parsed.get("pi"), 1e-9);
        assertEquals(6.022e23, (Double) parsed.get("sci"), 1e15);
        assertEquals(Double.POSITIVE_INFINITY, parsed.get("pos_inf"));
        assertEquals(Double.NEGATIVE_INFINITY, parsed.get("neg_inf"));
        assertTrue(Double.isNaN((Double) parsed.get("not_num")));
    }

    @Test
    void parsesInlineAndMultilineArraysWithTrailingComma() {
        String toml = """
                ports = [80, 443, 8443]
                nested = [
                    ["a", "b"], # first row
                    ["c", "d"],
                ]
                """;

        Map<String, Object> parsed = TomlParser.parse(toml);
        assertEquals(List.of(80L, 443L, 8443L), parsed.get("ports"));
        assertEquals(List.of(List.of("a", "b"), List.of("c", "d")), parsed.get("nested"));
    }

    @Test
    void writesAndRoundTripsDocument() {
        Map<String, Object> db = new LinkedHashMap<>();
        db.put("host", "db.internal");
        db.put("port", 5432L);
        db.put("ssl", true);
        db.put("replicas", List.of("r1", "r2"));

        Map<String, Object> doc = new LinkedHashMap<>();
        doc.put("service", "billing");
        doc.put("timeout", 2.5);
        doc.put("database", db);

        String written = TomlWriter.write(doc);
        assertTrue(written.contains("[database]"));
        assertTrue(written.contains("replicas = [\"r1\", \"r2\"]"));

        Map<String, Object> reparsed = TomlParser.parse(written);
        assertEquals(doc, reparsed);
    }

    @Test
    void rejectsDuplicateKeysAndInvalidSyntax() {
        assertThrows(TomlParseException.class, () -> TomlParser.parse("a = 1\na = 2\n"));
        assertThrows(TomlParseException.class, () -> TomlParser.parse("[sec]\na = 1\n[sec]\nb = 2\n"));
        assertThrows(TomlParseException.class, () -> TomlParser.parse("bad = 0123\n"));
        assertThrows(TomlParseException.class, () -> TomlParser.parse("unterminated = \"abc\n"));
    }

    @Test
    void rejectsNullValuesInWriter() {
        Map<String, Object> map = new LinkedHashMap<>();
        map.put("invalid", null);
        assertThrows(IllegalArgumentException.class, () -> TomlWriter.write(map));
    }
}
