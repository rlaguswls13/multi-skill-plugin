package com.msp.sys.fdprobe;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;

class FileDescriptorLimitProbeTest {

    @Test
    void classifiesOkWarningCriticalAndUnsupported() {
        assertEquals(FileDescriptorLimitProbe.Status.OK, FileDescriptorLimitProbe.evaluate(100, 1000, 0.7, 0.9).status());
        assertEquals(FileDescriptorLimitProbe.Status.WARNING, FileDescriptorLimitProbe.evaluate(750, 1000, 0.7, 0.9).status());
        assertEquals(FileDescriptorLimitProbe.Status.CRITICAL, FileDescriptorLimitProbe.evaluate(950, 1000, 0.7, 0.9).status());
        assertEquals(FileDescriptorLimitProbe.Status.UNSUPPORTED, FileDescriptorLimitProbe.evaluate(-1, -1, 0.7, 0.9).status());
    }

    @Test
    void liveProbeReturnsValidSnapshotOnAnyOs() {
        var snap = FileDescriptorLimitProbe.probe(0.75, 0.90);
        assertNotNull(snap.status());
    }

    @Test
    void rejectsInvalidThresholdOrdering() {
        assertThrows(IllegalArgumentException.class, () -> FileDescriptorLimitProbe.evaluate(10, 100, 0.9, 0.7));
    }
}
