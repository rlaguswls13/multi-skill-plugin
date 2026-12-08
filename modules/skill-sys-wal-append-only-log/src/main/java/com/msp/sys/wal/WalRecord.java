package com.msp.sys.wal;

import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.Objects;

/**
 * Immutable record stored in a {@link WriteAheadLog}.
 *
 * @param sequence 1-based monotonically increasing sequence number
 * @param offset   byte offset of the record header within the WAL file
 * @param payload  record payload bytes (defensively copied)
 */
public record WalRecord(long sequence, long offset, byte[] payload) {
    public WalRecord {
        if (sequence < 1) {
            throw new IllegalArgumentException("sequence must be >= 1");
        }
        if (offset < 0) {
            throw new IllegalArgumentException("offset must be >= 0");
        }
        Objects.requireNonNull(payload, "payload must not be null");
        payload = Arrays.copyOf(payload, payload.length);
    }

    @Override
    public byte[] payload() {
        return Arrays.copyOf(payload, payload.length);
    }

    /**
     * Decodes the payload as a UTF-8 string.
     */
    public String payloadAsUtf8() {
        return new String(payload, StandardCharsets.UTF_8);
    }
}
