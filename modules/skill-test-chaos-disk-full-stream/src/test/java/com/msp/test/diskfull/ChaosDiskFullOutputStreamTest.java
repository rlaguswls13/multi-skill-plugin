package com.msp.test.diskfull;

import org.junit.jupiter.api.Test;

import java.io.ByteArrayOutputStream;
import java.io.IOException;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ChaosDiskFullOutputStreamTest {

    @Test
    void allowsWritesUpToQuotaThenThrowsEnospc() throws IOException {
        var baos = new ByteArrayOutputStream();
        try (var chaos = new ChaosDiskFullOutputStream(baos, 5)) {
            chaos.write(new byte[]{1, 2, 3});
            chaos.write(4);
            chaos.write(5);
            assertEquals(5L, chaos.writtenBytes());
            IOException ex = assertThrows(IOException.class, () -> chaos.write(6));
            assertTrue(ex.getMessage().contains("ENOSPC"));
        }
    }

    @Test
    void rejectsArrayWriteExceedingRemainingQuota() throws IOException {
        var baos = new ByteArrayOutputStream();
        try (var chaos = new ChaosDiskFullOutputStream(baos, 3)) {
            assertThrows(IOException.class, () -> chaos.write(new byte[]{1, 2, 3, 4}));
            assertEquals(0L, chaos.writtenBytes());
        }
    }

    @Test
    void rejectsNegativeQuota() {
        assertThrows(IllegalArgumentException.class,
                () -> new ChaosDiskFullOutputStream(new ByteArrayOutputStream(), -1));
    }
}
