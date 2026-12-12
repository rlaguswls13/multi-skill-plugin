package com.msp.test.jsonsnapshot;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.*;

class JsonSnapshotVerifierTest {

    @Test
    void comparesJsonInsensitivelyToObjectKeyOrderAndNumericScale() {
        String expected = """
                {
                  "status": "OK",
                  "amount": 100.0,
                  "meta": { "region": "ap-northeast-2", "retries": 0 },
                  "items": [1, 2, 3]
                }
                """;
        String actual = """
                {"items":[1,2,3],"meta":{"retries":0,"region":"ap-northeast-2"},"amount":100.00,"status":"OK"}
                """;

        JsonSnapshotVerifier verifier = JsonSnapshotVerifier.create();
        SnapshotVerificationResult result = verifier.compareJson(expected, actual);

        assertTrue(result.matched());
        assertFalse(result.updated());
        assertTrue(result.diffs().isEmpty());
    }

    @Test
    void ignoresConfiguredDynamicFieldsAtAnyDepthOrPath() {
        String expected = """
                {
                  "requestId": "req-001",
                  "timestamp": "2026-01-01T00:00:00Z",
                  "payload": {
                    "orderId": "ORD-42",
                    "timestamp": "2026-01-01T00:00:01Z"
                  }
                }
                """;
        String actual = """
                {
                  "requestId": "req-999",
                  "timestamp": "2026-12-31T23:59:59Z",
                  "payload": {
                    "orderId": "ORD-42",
                    "timestamp": "2026-12-31T23:59:59Z"
                  }
                }
                """;

        JsonSnapshotVerifier verifier = JsonSnapshotVerifier.builder()
                .ignoreFields("timestamp", "requestId")
                .build();

        assertDoesNotThrow(() -> verifier.assertMatches(expected, actual));
    }

    @Test
    void producesStructuredDiffReportForMissingExtraValueAndTypeMismatches() {
        String expected = """
                {
                  "user": "alice",
                  "age": 30,
                  "active": true,
                  "role": "ADMIN"
                }
                """;
        String actual = """
                {
                  "user": "bob",
                  "age": "30",
                  "extraField": 123
                }
                """;

        JsonSnapshotVerifier verifier = JsonSnapshotVerifier.create();
        SnapshotVerificationResult result = verifier.compareJson(expected, actual);

        assertFalse(result.matched());
        assertEquals(5, result.diffs().size());
        assertTrue(result.diffs().stream().anyMatch(d -> d.path().equals("$.user") && d.type() == SnapshotDiff.DiffType.VALUE_MISMATCH));
        assertTrue(result.diffs().stream().anyMatch(d -> d.path().equals("$.age") && d.type() == SnapshotDiff.DiffType.TYPE_MISMATCH));
        assertTrue(result.diffs().stream().anyMatch(d -> d.path().equals("$.active") && d.type() == SnapshotDiff.DiffType.MISSING));
        assertTrue(result.diffs().stream().anyMatch(d -> d.path().equals("$.role") && d.type() == SnapshotDiff.DiffType.MISSING));
        assertTrue(result.diffs().stream().anyMatch(d -> d.path().equals("$.extraField") && d.type() == SnapshotDiff.DiffType.EXTRA));

        AssertionError error = assertThrows(AssertionError.class, () -> verifier.assertMatches(expected, actual));
        assertTrue(error.getMessage().contains("Snapshot MISMATCH (5 differences)"));
    }

    @Test
    void goldenFileUpdateModeCreatesSnapshotAndSubsequentVerifyMatches(@TempDir Path tempDir) {
        Path golden = tempDir.resolve("snapshots/order-response.json");
        String actual1 = """
                {"requestId":"r-1","orderId":"ORD-100","total":45000,"timestamp":"2026-07-01T10:00:00Z"}
                """;
        String actual2 = """
                {"total":45000,"orderId":"ORD-100","requestId":"r-2","timestamp":"2026-07-02T11:30:00Z"}
                """;

        // 1. Update mode writes canonical golden file
        JsonSnapshotVerifier updater = JsonSnapshotVerifier.builder()
                .ignoreFields("requestId", "timestamp")
                .updateSnapshots(true)
                .build();
        SnapshotVerificationResult updateResult = updater.assertMatches(golden, actual1);
        assertTrue(updateResult.matched());
        assertTrue(updateResult.updated());
        assertTrue(Files.exists(golden));

        // 2. Verify mode matches subsequent response with different key order and dynamic fields
        JsonSnapshotVerifier verifier = JsonSnapshotVerifier.builder()
                .ignoreFields("requestId", "timestamp")
                .updateSnapshots(false)
                .build();
        SnapshotVerificationResult verifyResult = verifier.assertMatches(golden, actual2);
        assertTrue(verifyResult.matched());
        assertFalse(verifyResult.updated());
    }

    @Test
    void missingGoldenFileInVerifyModeFailsWithMissingDiff(@TempDir Path tempDir) {
        Path missing = tempDir.resolve("does-not-exist.json");
        JsonSnapshotVerifier verifier = JsonSnapshotVerifier.create();

        SnapshotVerificationResult result = verifier.verify(missing, "{\"ok\":true}");
        assertFalse(result.matched());
        assertEquals(1, result.diffs().size());
        assertEquals(SnapshotDiff.DiffType.MISSING, result.diffs().get(0).type());
    }

    @Test
    void malformedJsonThrowsIllegalArgumentException() {
        JsonSnapshotVerifier verifier = JsonSnapshotVerifier.create();
        assertThrows(IllegalArgumentException.class, () -> verifier.compareJson("{invalid", "{}"));
        assertThrows(IllegalArgumentException.class, () -> verifier.compareJson("{}", "   "));
    }
}
