package com.msp.sys.mmapring;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class FileRingBufferTest {

    @Test
    void basicWriteReadAndAvailableTracking(@TempDir Path tempDir) throws IOException {
        Path ringFile = tempDir.resolve("ipc/channel.ring");
        try (FileRingBuffer ring = FileRingBuffer.open(ringFile, 128)) {
            assertEquals(128, ring.capacity());
            assertEquals(0, ring.available());
            assertEquals(128, ring.freeSpace());
            assertTrue(ring.isEmpty());

            assertTrue(ring.writeUtf8("hello"));
            assertTrue(ring.writeUtf8("world!"));
            assertEquals((4 + 5) + (4 + 6), ring.available());
            assertEquals(2L, ring.totalFramesWritten());

            assertEquals(Optional.of("hello"), ring.readUtf8());
            assertEquals(Optional.of("world!"), ring.readUtf8());
            assertEquals(Optional.empty(), ring.read());
            assertEquals(0, ring.available());
        }
    }

    @Test
    void wrapAroundFramingPreservesLengthPrefixAndPayloadAcrossBoundary(@TempDir Path tempDir) throws IOException {
        Path ringFile = tempDir.resolve("wrap.ring");
        // Small capacity (32 bytes) forces both length-prefix and payload wrap-around
        try (FileRingBuffer ring = FileRingBuffer.open(ringFile, 32)) {
            for (int i = 0; i < 50; i++) {
                String msg = "msg-" + String.format("%03d", i); // 7 bytes + 4 prefix = 11 bytes
                assertTrue(ring.writeUtf8(msg), "Failed writing iteration " + i);
                assertEquals(Optional.of(msg), ring.readUtf8(), "Mismatch reading iteration " + i);
            }
            assertTrue(ring.isEmpty());
            assertEquals(50L, ring.totalFramesWritten());
        }
    }

    @Test
    void returnsFalseWhenBufferFullAndRecoversAfterRead(@TempDir Path tempDir) throws IOException {
        Path ringFile = tempDir.resolve("full.ring");
        try (FileRingBuffer ring = FileRingBuffer.open(ringFile, 24)) {
            assertTrue(ring.write("12345678".getBytes(StandardCharsets.UTF_8))); // 12 bytes
            assertTrue(ring.write("abcdefgh".getBytes(StandardCharsets.UTF_8))); // 12 bytes -> full (24/24)
            assertEquals(0, ring.freeSpace());

            assertFalse(ring.write("x".getBytes(StandardCharsets.UTF_8))); // no room

            assertEquals(Optional.of("12345678"), ring.readUtf8());
            assertEquals(12, ring.freeSpace());
            assertTrue(ring.write("new-data".getBytes(StandardCharsets.UTF_8)));
            assertEquals(Optional.of("abcdefgh"), ring.readUtf8());
            assertEquals(Optional.of("new-data"), ring.readUtf8());
        }
    }

    @Test
    void ipcAcrossSeparateProducerAndConsumerHandles(@TempDir Path tempDir) throws IOException {
        Path ringFile = tempDir.resolve("ipc.ring");
        try (FileRingBuffer producer = FileRingBuffer.open(ringFile, 64);
             FileRingBuffer consumer = FileRingBuffer.openExisting(ringFile)) {

            assertTrue(producer.writeUtf8("event-1"));
            assertTrue(producer.writeUtf8("event-2"));

            assertEquals(Optional.of("event-1"), consumer.readUtf8());
            assertTrue(producer.writeUtf8("event-3"));
            assertEquals(Optional.of("event-2"), consumer.readUtf8());
            assertEquals(Optional.of("event-3"), consumer.readUtf8());
            assertTrue(consumer.isEmpty());
        }
    }

    @Test
    void reopenPreservesUnreadMessagesAndResetClearsState(@TempDir Path tempDir) throws IOException {
        Path ringFile = tempDir.resolve("persist.ring");
        try (FileRingBuffer ring = FileRingBuffer.open(ringFile, 64)) {
            assertTrue(ring.writeUtf8("persisted-frame"));
            ring.force();
        }

        try (FileRingBuffer reopened = FileRingBuffer.open(ringFile, 64)) {
            assertFalse(reopened.isEmpty());
            assertEquals(Optional.of("persisted-frame"), reopened.readUtf8());
            assertTrue(reopened.writeUtf8("discard-me"));
            reopened.reset();
            assertTrue(reopened.isEmpty());
            assertEquals(Optional.empty(), reopened.read());
        }
    }

    @Test
    void emptyPayloadOversizedPayloadAndInvalidArguments(@TempDir Path tempDir) throws IOException {
        Path ringFile = tempDir.resolve("edge.ring");
        assertThrows(IllegalArgumentException.class, () -> FileRingBuffer.open(ringFile, 4));

        try (FileRingBuffer ring = FileRingBuffer.open(ringFile, 16)) {
            assertTrue(ring.write(new byte[0]));
            assertArrayEquals(new byte[0], ring.read().orElseThrow());

            // 4 + 13 = 17 > 16
            assertThrows(IllegalArgumentException.class, () -> ring.write(new byte[13]));
        }

        // Capacity mismatch on reopen
        assertThrows(IllegalArgumentException.class, () -> FileRingBuffer.open(ringFile, 32));
    }
}
