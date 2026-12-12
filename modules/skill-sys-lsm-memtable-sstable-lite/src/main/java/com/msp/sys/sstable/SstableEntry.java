package com.msp.sys.sstable;

import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.Objects;

/**
 * A single key-value entry stored in an SSTable, optionally representing a deletion tombstone.
 */
public record SstableEntry(String key, byte[] value, boolean tombstone) {

    public SstableEntry {
        Objects.requireNonNull(key, "key must not be null");
        if (tombstone) {
            value = null;
        } else {
            Objects.requireNonNull(value, "value must not be null for live entry");
            value = Arrays.copyOf(value, value.length);
        }
    }

    public static SstableEntry live(String key, byte[] value) {
        return new SstableEntry(key, value, false);
    }

    public static SstableEntry deleted(String key) {
        return new SstableEntry(key, null, true);
    }

    @Override
    public byte[] value() {
        return value == null ? null : Arrays.copyOf(value, value.length);
    }

    public String valueAsUtf8() {
        return value == null ? null : new String(value, StandardCharsets.UTF_8);
    }
}
