package com.msp.sys.wal;

/**
 * Summary of the WAL scan and tail-truncation recovery performed when opening a {@link WriteAheadLog}.
 *
 * @param validRecordCount   number of valid records verified from offset 0
 * @param lastSequence       highest valid sequence number (0 if log is empty)
 * @param validEndOffset     byte offset immediately after the last valid record
 * @param truncatedBytes     number of corrupted or partial tail bytes truncated during recovery
 * @param corruptionDetected true if a partial or corrupted tail was detected and truncated
 */
public record WalRecoveryReport(
        int validRecordCount,
        long lastSequence,
        long validEndOffset,
        long truncatedBytes,
        boolean corruptionDetected
) {
}
