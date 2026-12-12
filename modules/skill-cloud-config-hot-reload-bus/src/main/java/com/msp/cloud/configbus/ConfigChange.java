package com.msp.cloud.configbus;

import java.util.Objects;

/**
 * Represents a single key delta between two configuration snapshots.
 *
 * @param key      configuration key
 * @param type     {@link ConfigChangeType#ADDED}, {@link ConfigChangeType#MODIFIED}, or {@link ConfigChangeType#REMOVED}
 * @param oldValue previous value ({@code null} when {@code ADDED})
 * @param newValue new value ({@code null} when {@code REMOVED})
 */
public record ConfigChange(String key, ConfigChangeType type, String oldValue, String newValue) {

    public ConfigChange {
        if (key == null || key.isBlank()) {
            throw new IllegalArgumentException("key must not be blank");
        }
        Objects.requireNonNull(type, "type must not be null");
    }
}
