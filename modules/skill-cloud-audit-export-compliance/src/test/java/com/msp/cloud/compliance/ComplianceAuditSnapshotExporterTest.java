package com.msp.cloud.compliance;

import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

class ComplianceAuditSnapshotExporterTest {

    @Test
    void exportsDeterministicSnapshotAndRedactsSecrets() {
        Instant t = Instant.parse("2026-01-01T00:00:00Z");
        var snap = ComplianceAuditSnapshotExporter.export(
                "SOC2", t,
                Map.of("db.password", "topsecret", "tls.enabled", "true"),
                Map.of("admin", Set.of("READ", "WRITE")));
        assertTrue(snap.canonicalJson().contains("***REDACTED***"));
        assertFalse(snap.canonicalJson().contains("topsecret"));
        assertEquals(64, snap.sha256Hex().length());
    }

    @Test
    void producesIdenticalDigestRegardlessOfInputMapOrder() {
        Instant t = Instant.parse("2026-01-01T00:00:00Z");
        var s1 = ComplianceAuditSnapshotExporter.export("ISO27001", t, Map.of("b", "2", "a", "1"), Map.of());
        var s2 = ComplianceAuditSnapshotExporter.export("ISO27001", t, Map.of("a", "1", "b", "2"), Map.of());
        assertEquals(s1.sha256Hex(), s2.sha256Hex());
    }

    @Test
    void includesSortedRolePermissions() {
        var snap = ComplianceAuditSnapshotExporter.export(
                "SOC2", Instant.EPOCH, Map.of(), Map.of("ops", Set.of("DEPLOY", "AUDIT")));
        assertTrue(snap.canonicalJson().contains("\"ops\":[\"AUDIT\",\"DEPLOY\"]"));
    }
}
