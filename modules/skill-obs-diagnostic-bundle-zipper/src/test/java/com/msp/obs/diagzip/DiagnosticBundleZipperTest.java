package com.msp.obs.diagzip;

import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class DiagnosticBundleZipperTest {

    @Test
    void bundlesCoreFilesAndExtras() {
        byte[] zip = DiagnosticBundleZipper.createBundle(
                Map.of("app.env", "prod"),
                Map.of("notes.txt", "incident-42"));
        List<String> entries = DiagnosticBundleZipper.listEntries(zip);
        assertTrue(entries.containsAll(List.of("threads.txt", "jvm-metrics.txt", "config-sanitized.properties", "notes.txt")));
    }

    @Test
    void masksSensitiveConfigKeys() {
        byte[] zip = DiagnosticBundleZipper.createBundle(
                Map.of("db.password", "s3cr3t", "api.token", "tok_123", "app.name", "orders"),
                Map.of());
        String cfg = DiagnosticBundleZipper.readEntry(zip, "config-sanitized.properties");
        assertNotNull(cfg);
        assertFalse(cfg.contains("s3cr3t"));
        assertFalse(cfg.contains("tok_123"));
        assertTrue(cfg.contains("db.password=***MASKED***"));
        assertTrue(cfg.contains("app.name=orders"));
    }

    @Test
    void capturesThreadDumpAndJvmMetrics() {
        byte[] zip = DiagnosticBundleZipper.createBundle(Map.of(), Map.of());
        String metrics = DiagnosticBundleZipper.readEntry(zip, "jvm-metrics.txt");
        assertNotNull(metrics);
        assertTrue(metrics.contains("processors="));
        assertFalse(DiagnosticBundleZipper.readEntry(zip, "threads.txt").isBlank());
    }
}
