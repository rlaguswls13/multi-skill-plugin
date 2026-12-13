package com.msp.fmt.jsondupkey;

import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.io.StringReader;

import static org.junit.jupiter.api.Assertions.*;

class JsonDuplicateKeyDetectorTest {

    @Test
    void reportsNoDuplicatesOnCleanNestedJson() {
        String json = """
                {
                  "user": { "id": 1, "role": "USER" },
                  "items": [
                    { "id": 10, "name": "a" },
                    { "id": 20, "name": "b" }
                  ]
                }
                """;
        DuplicateKeyReport report = JsonDuplicateKeyDetector.scan(json);
        assertFalse(report.hasDuplicates());
        assertTrue(report.findings().isEmpty());
        assertEquals(4, report.totalObjectsScanned());
        assertEquals(8, report.totalKeysScanned());
    }

    @Test
    void detectsTopLevelDuplicateKeyWithExactLineColumnAndValues() {
        String json = "{\n  \"role\": \"USER\",\n  \"role\": \"ADMIN\"\n}";
        DuplicateKeyReport report = JsonDuplicateKeyDetector.scan(json);

        assertTrue(report.hasDuplicates());
        assertEquals(1, report.findings().size());
        DuplicateKeyFinding f = report.findings().get(0);
        assertEquals("/role", f.jsonPointer());
        assertEquals("role", f.key());
        assertEquals(2, f.firstLine());
        assertEquals(3, f.firstColumn());
        assertEquals(3, f.duplicateLine());
        assertEquals(3, f.duplicateColumn());
        assertEquals("\"USER\"", f.firstValueSnippet());
        assertEquals("\"ADMIN\"", f.duplicateValueSnippet());
    }

    @Test
    void detectsDeeplyNestedDuplicateInsideArrayWithoutFlaggingSiblings() {
        String json = """
                {
                  "users": [
                    { "id": 1, "active": true },
                    { "id": 2, "active": false, "active": true }
                  ]
                }
                """;
        DuplicateKeyReport report = JsonDuplicateKeyDetector.scan(json);
        assertEquals(1, report.findings().size());
        DuplicateKeyFinding f = report.findings().get(0);
        assertEquals("/users/1/active", f.jsonPointer());
        assertEquals("false", f.firstValueSnippet());
        assertEquals("true", f.duplicateValueSnippet());
    }

    @Test
    void detectsUnicodeEscapedDuplicateKeyBypassAttempt() {
        // Security test: "\u0061dmin" unescapes to "admin"
        String json = "{\"\\u0061dmin\": false, \"admin\": true}";
        DuplicateKeyReport report = JsonDuplicateKeyDetector.scan(json);

        assertTrue(report.hasDuplicates());
        assertEquals(1, report.findings().size());
        DuplicateKeyFinding f = report.findings().get(0);
        assertEquals("/admin", f.jsonPointer());
        assertEquals("admin", f.key());
        assertEquals("false", f.firstValueSnippet());
        assertEquals("true", f.duplicateValueSnippet());
    }

    @Test
    void escapesJsonPointerSpecialCharactersTildeAndSlash() {
        String json = "{\"a/b\": {\"m~n\": 1, \"m~n\": 2}}";
        DuplicateKeyReport report = JsonDuplicateKeyDetector.scan(json);

        assertEquals(1, report.findings().size());
        assertEquals("/a~1b/m~0n", report.findings().get(0).jsonPointer());
    }

    @Test
    void supportsReaderAndAssertNoDuplicatesAndRejectsMalformedJson() throws IOException {
        String dupJson = "{\"k\": 1, \"k\": 2}";
        DuplicateKeyReport fromReader = JsonDuplicateKeyDetector.scan(new StringReader(dupJson));
        assertTrue(fromReader.hasDuplicates());
        assertTrue(JsonDuplicateKeyDetector.hasDuplicateKeys(dupJson));

        DuplicateKeyDetectedException ex = assertThrows(
                DuplicateKeyDetectedException.class,
                () -> JsonDuplicateKeyDetector.assertNoDuplicates(dupJson));
        assertEquals("/k", ex.report().findings().get(0).jsonPointer());

        assertThrows(JsonScanException.class, () -> JsonDuplicateKeyDetector.scan("{\"k\": }"));
        assertThrows(JsonScanException.class, () -> JsonDuplicateKeyDetector.scan("{\"k\": 1} trailing"));
    }

    @Test
    void detectsMultipleDuplicatesAndNestedDuplicatesInsideDuplicateValue() {
        String json = "{\"a\": 1, \"a\": {\"x\": 1, \"x\": 2}, \"a\": 3}";
        DuplicateKeyReport report = JsonDuplicateKeyDetector.scan(json);

        assertEquals(3, report.findings().size());
        assertEquals("/a/x", report.findings().get(0).jsonPointer());
        assertEquals("/a", report.findings().get(1).jsonPointer());
        assertEquals("/a", report.findings().get(2).jsonPointer());
        assertEquals("3", report.findings().get(2).duplicateValueSnippet());
    }
}
