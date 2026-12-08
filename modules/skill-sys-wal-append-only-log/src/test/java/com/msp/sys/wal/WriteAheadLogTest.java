package com.msp.sys.wal;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.channels.FileChannel;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class WriteAheadLogTest {

    @Test
    void appendCloseReopenAndReplaySequentially(@TempDir Path tempDir) throws IOException {
        Path walPath = tempDir.resolve("tx.wal");

        try (WriteAheadLog wal = WriteAheadLog.open(walPath)) {
            assertEquals(0, wal.lastSequence());
            assertEquals(1, wal.appendUtf8("BEGIN tx=1"));
            assertEquals(2, wal.appendUtf8("PUT key=alpha val=100"));
            assertEquals(3, wal.appendUtf8("COMMIT tx=1"));
            wal.sync();
        }

        try (WriteAheadLog reopened = WriteAheadLog.open(walPath)) {
            WalRecoveryReport report = reopened.recoveryReport();
            assertFalse(report.corruptionDetected());
            assertEquals(3, report.validRecordCount());
            assertEquals(3, report.lastSequence());
            assertEquals(0, report.truncatedBytes());

            List<String> replayed = new ArrayList<>();
            int count = reopened.replay(rec -> replayed.add(rec.sequence() + ":" + rec.payloadAsUtf8()));
            assertEquals(3, count);
            assertEquals(List.of("1:BEGIN tx=1", "2:PUT key=alpha val=100", "3:COMMIT tx=1"), replayed);
        }
    }

    @Test
    void emptyAndLargePayloadsRoundTrip(@TempDir Path tempDir) throws IOException {
        Path walPath = tempDir.resolve("mixed.wal");
        byte[] large = new byte[65536];
        for (int i = 0; i < large.length; i++) {
            large[i] = (byte) (i * 31);
        }

        try (WriteAheadLog wal = WriteAheadLog.open(walPath, false)) {
            wal.append(new byte[0]);
            wal.append(large);

            List<WalRecord> records = wal.readAll();
            assertEquals(2, records.size());
            assertEquals(0, records.get(0).payload().length);
            assertArrayEquals(large, records.get(1).payload());
        }
    }

    @Test
    void partialTailWriteIsTruncatedOnReopen(@TempDir Path tempDir) throws IOException {
        Path walPath = tempDir.resolve("partial.wal");
        long validSize;

        try (WriteAheadLog wal = WriteAheadLog.open(walPath)) {
            wal.appendUtf8("event-1");
            wal.appendUtf8("event-2");
            validSize = wal.sizeBytes();
        }

        // Simulate crash mid-write by appending 11 garbage/partial bytes
        Files.write(walPath, new byte[]{0x57, 0x41, 0x4C, 0x31, 0, 0, 0, 0, 0, 0, 3}, StandardOpenOption.APPEND);

        try (WriteAheadLog recovered = WriteAheadLog.open(walPath)) {
            WalRecoveryReport report = recovered.recoveryReport();
            assertTrue(report.corruptionDetected());
            assertEquals(2, report.validRecordCount());
            assertEquals(2, report.lastSequence());
            assertEquals(validSize, report.validEndOffset());
            assertEquals(11, report.truncatedBytes());
            assertEquals(validSize, Files.size(walPath));

            // Subsequent appends must continue cleanly at sequence 3
            assertEquals(3, recovered.appendUtf8("event-3"));
            List<WalRecord> all = recovered.readAll();
            assertEquals(3, all.size());
            assertEquals("event-3", all.get(2).payloadAsUtf8());
        }
    }

    @Test
    void crc32BitFlipInTailRecordTriggersRecoveryTruncation(@TempDir Path tempDir) throws IOException {
        Path walPath = tempDir.resolve("corrupt-crc.wal");
        long sizeAfterFirst;

        try (WriteAheadLog wal = WriteAheadLog.open(walPath)) {
            wal.appendUtf8("good-record-1");
            sizeAfterFirst = wal.sizeBytes();
            wal.appendUtf8("corrupted-record-2");
        }

        // Flip the last byte of record 2's payload
        try (FileChannel ch = FileChannel.open(walPath, StandardOpenOption.READ, StandardOpenOption.WRITE)) {
            long lastBytePos = ch.size() - 1;
            ByteBuffer b = ByteBuffer.allocate(1);
            ch.read(b, lastBytePos);
            b.flip();
            byte flipped = (byte) (b.get() ^ 0xFF);
            ch.write(ByteBuffer.wrap(new byte[]{flipped}), lastBytePos);
        }

        try (WriteAheadLog recovered = WriteAheadLog.open(walPath)) {
            WalRecoveryReport report = recovered.recoveryReport();
            assertTrue(report.corruptionDetected());
            assertEquals(1, report.validRecordCount());
            assertEquals(1, report.lastSequence());
            assertEquals(sizeAfterFirst, report.validEndOffset());
            assertTrue(report.truncatedBytes() > 0);

            List<WalRecord> records = recovered.readAll();
            assertEquals(1, records.size());
            assertEquals("good-record-1", records.get(0).payloadAsUtf8());
        }
    }

    @Test
    void corruptedMagicAtTailTriggersRecoveryTruncation(@TempDir Path tempDir) throws IOException {
        Path walPath = tempDir.resolve("bad-magic.wal");

        try (WriteAheadLog wal = WriteAheadLog.open(walPath)) {
            wal.appendUtf8("valid-1");
        }

        Files.write(walPath, new byte[]{0x00, 0x00, 0x00, 0x00, 1, 2, 3, 4, 5, 6, 7, 8, 9, 10, 11, 12, 13, 14, 15, 16},
                StandardOpenOption.APPEND);

        try (WriteAheadLog recovered = WriteAheadLog.open(walPath)) {
            assertTrue(recovered.recoveryReport().corruptionDetected());
            assertEquals(1, recovered.recoveryReport().validRecordCount());
            assertEquals(20, recovered.recoveryReport().truncatedBytes());
        }
    }

    @Test
    void operationsAfterCloseThrowIllegalStateException(@TempDir Path tempDir) throws IOException {
        Path walPath = tempDir.resolve("closed.wal");
        WriteAheadLog wal = WriteAheadLog.open(walPath);
        wal.appendUtf8("before-close");
        wal.close();

        assertThrows(IllegalStateException.class, () -> wal.appendUtf8("after-close"));
        assertThrows(IllegalStateException.class, wal::readAll);
        assertThrows(IllegalStateException.class, wal::sync);
    }

    @Test
    void rejectNullPayload(@TempDir Path tempDir) throws IOException {
        try (WriteAheadLog wal = WriteAheadLog.open(tempDir.resolve("null.wal"))) {
            assertThrows(NullPointerException.class, () -> wal.append(null));
            assertThrows(NullPointerException.class, () -> wal.appendUtf8(null));
        }
    }
}
