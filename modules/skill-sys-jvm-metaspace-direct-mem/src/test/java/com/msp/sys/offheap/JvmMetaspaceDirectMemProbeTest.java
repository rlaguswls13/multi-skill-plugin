package com.msp.sys.offheap;

import org.junit.jupiter.api.Test;

import java.nio.ByteBuffer;

import static org.junit.jupiter.api.Assertions.*;

class JvmMetaspaceDirectMemProbeTest {

    @Test
    void samplesLiveMetaspaceAndNonHeapPools() {
        var snap = JvmMetaspaceDirectMemProbe.sample();
        assertNotNull(snap.metaspace());
        assertTrue(snap.metaspace().usedBytes() > 0);
        assertFalse(snap.nonHeapPools().isEmpty());
    }

    @Test
    void reflectsAllocatedDirectByteBuffer() {
        ByteBuffer buf = ByteBuffer.allocateDirect(64 * 1024);
        var snap = JvmMetaspaceDirectMemProbe.sample();
        assertNotNull(snap.directBuffers());
        assertTrue(snap.directBuffers().usedBytes() >= 64 * 1024);
        assertTrue(buf.isDirect());
    }

    @Test
    void computesTotalOffHeapUsedBytes() {
        var snap = JvmMetaspaceDirectMemProbe.sample();
        assertTrue(snap.totalOffHeapUsedBytes() >= snap.metaspace().usedBytes());
    }
}
