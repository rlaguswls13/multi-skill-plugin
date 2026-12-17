package com.msp.prob.cusum;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class CusumChangepointDetectorTest {

    @Test
    void detectsUpwardMeanShift() {
        var det = new CusumChangepointDetector(50.0, 1.0, 10.0);
        for (int i = 0; i < 5; i++) {
            assertFalse(det.update(50.0).detected());
        }
        CusumChangepointDetector.CusumDecision last = null;
        for (int i = 0; i < 5; i++) {
            last = det.update(54.0);
        }
        assertNotNull(last);
        assertEquals(CusumChangepointDetector.Direction.UPWARD_SHIFT, last.direction());
    }

    @Test
    void detectsDownwardMeanShiftAndResets() {
        var det = new CusumChangepointDetector(100.0, 1.0, 10.0);
        CusumChangepointDetector.CusumDecision last = null;
        for (int i = 0; i < 5; i++) {
            last = det.update(95.0);
        }
        assertEquals(CusumChangepointDetector.Direction.DOWNWARD_SHIFT, last.direction());
        det.reset();
        assertFalse(det.update(100.0).detected());
    }

    @Test
    void validatesParameters() {
        assertThrows(IllegalArgumentException.class, () -> new CusumChangepointDetector(0.0, -1.0, 5.0));
        assertThrows(IllegalArgumentException.class, () -> new CusumChangepointDetector(0.0, 1.0, 0.0));
    }
}
