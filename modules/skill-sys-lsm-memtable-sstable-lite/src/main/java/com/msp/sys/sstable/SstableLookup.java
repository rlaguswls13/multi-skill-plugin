package com.msp.sys.sstable;

import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.Optional;

/**
 * Result of a point lookup in an SSTable, distinguishing a live value, a deletion tombstone,
 * and a key absence.
 */
public record SstableLookup(Status status, byte[] value) {

    public enum Status {
        FOUND,
        TOMBSTONE,
        NOT_FOUND
    }

    public SstableLookup {
        value = value == null ? null : Arrays.copyOf(value, value.length);
    }

    public static SstableLookup found(byte[] value) {
        return new SstableLookup(Status.FOUND, value);
    }

    public static SstableLookup tombstone() {
        return new SstableLookup(Status.TOMBSTONE, null);
    }

    public static SstableLookup notFound() {
        return new SstableLookup(Status.NOT_FOUND, null);
    }

    public boolean isFound() {
        return status == Status.FOUND;
    }

    public boolean isTombstone() {
        return status == Status.TOMBSTONE;
    }

    public boolean isNotFound() {
        return status == Status.NOT_FOUND;
    }

    @Override
    public byte[] value() {
        return value == null ? null : Arrays.copyOf(value, value.length);
    }

    public Optional<byte[]> valueOptional() {
        return status == Status.FOUND ? Optional.of(value()) : Optional.empty();
    }

    public Optional<String> valueAsUtf8() {
        return status == Status.FOUND ? Optional.of(new String(value, StandardCharsets.UTF_8)) : Optional.empty();
    }
}
