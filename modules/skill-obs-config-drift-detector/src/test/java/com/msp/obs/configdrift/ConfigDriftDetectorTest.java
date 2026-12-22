package com.msp.obs.configdrift;

import org.junit.jupiter.api.Test;

import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

class ConfigDriftDetectorTest {

    @Test
    void detectsAddedRemovedModifiedAndMasksSecrets() {
        var base = Map.of("db.pool.size", "10", "db.password", "oldpass", "legacy.flag", "true");
        var cur = Map.of("db.pool.size", "20", "db.password", "newpass", "feature.x", "on");

        var report = ConfigDriftDetector.detect(base, cur);
        assertTrue(report.hasDrift());
        assertEquals(4, report.entries().size());

        var passEntry = report.entries().stream().filter(e -> e.key().equals("db.password")).findFirst().orElseThrow();
        assertTrue(passEntry.masked());
        assertEquals("***", passEntry.baselineValue());
        assertEquals("***", passEntry.currentValue());
    }

    @Test
    void honorsIgnoredKeysAndReportsCleanWhenIdentical() {
        var base = Map.of("a", "1", "pod.ip", "10.0.0.1");
        var cur = Map.of("a", "1", "pod.ip", "10.0.0.2");
        assertFalse(ConfigDriftDetector.detect(base, cur, Set.of("pod.ip")).hasDrift());
    }

    @Test
    void rejectsNullMaps() {
        assertThrows(NullPointerException.class, () -> ConfigDriftDetector.detect(null, Map.of()));
    }
}
