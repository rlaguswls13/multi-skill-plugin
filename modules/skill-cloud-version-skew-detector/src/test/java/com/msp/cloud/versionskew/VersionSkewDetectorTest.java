package com.msp.cloud.versionskew;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class VersionSkewDetectorTest {

    @Test
    void classifiesCompatibleWarningAndForceUpdate() {
        var detector = new VersionSkewDetector("2.0.0", "2.5.0");
        assertEquals(VersionSkewDetector.CompatibilityStatus.FORCE_UPDATE_REQUIRED, detector.evaluate("1.9.9").status());
        assertEquals(VersionSkewDetector.CompatibilityStatus.DEPRECATION_WARNING, detector.evaluate("v2.3.1").status());
        assertEquals(VersionSkewDetector.CompatibilityStatus.COMPATIBLE, detector.evaluate("2.5.0").status());
        assertEquals(VersionSkewDetector.CompatibilityStatus.COMPATIBLE, detector.evaluate("3.0.0-rc1").status());
    }

    @Test
    void rejectsInvalidVersionFormat() {
        var detector = new VersionSkewDetector("1.0.0", "1.2.0");
        assertThrows(IllegalArgumentException.class, () -> detector.evaluate("1.2"));
    }

    @Test
    void rejectsRecommendedLowerThanMinSupported() {
        assertThrows(IllegalArgumentException.class, () -> new VersionSkewDetector("2.0.0", "1.5.0"));
    }
}
