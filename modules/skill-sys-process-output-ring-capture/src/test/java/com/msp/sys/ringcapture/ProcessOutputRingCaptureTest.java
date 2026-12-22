package com.msp.sys.ringcapture;

import org.junit.jupiter.api.Test;

import java.io.ByteArrayInputStream;
import java.nio.charset.StandardCharsets;

import static org.junit.jupiter.api.Assertions.*;

class ProcessOutputRingCaptureTest {

    @Test
    void retainsTailBytesWhenInputExceedsCapacity() throws Exception {
        var ring = new ProcessOutputRingCapture(6);
        ring.drain(new ByteArrayInputStream("0123456789".getBytes(StandardCharsets.UTF_8)));
        assertEquals("456789", ring.snapshotUtf8());
        assertEquals(10L, ring.totalBytesWritten());
        assertEquals(4L, ring.truncatedBytes());
        assertTrue(ring.wasTruncated());
    }

    @Test
    void preservesFullContentWhenWithinCapacity() throws Exception {
        var ring = new ProcessOutputRingCapture(32);
        ring.write("hello".getBytes(StandardCharsets.UTF_8));
        assertEquals("hello", ring.snapshotUtf8());
        assertFalse(ring.wasTruncated());
        assertEquals(0L, ring.truncatedBytes());
    }

    @Test
    void rejectsNonPositiveCapacity() {
        assertThrows(IllegalArgumentException.class, () -> new ProcessOutputRingCapture(0));
    }
}
