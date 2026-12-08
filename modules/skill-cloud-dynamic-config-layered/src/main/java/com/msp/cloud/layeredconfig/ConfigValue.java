package com.msp.cloud.layeredconfig;

import java.util.Objects;

/**
 * Resolved configuration value paired with the {@link ConfigLayer} that supplied it.
 */
public record ConfigValue(String key, String rawValue, ConfigLayer sourceLayer) {

    public ConfigValue {
        if (key == null || key.isBlank()) {
            throw new IllegalArgumentException("key must not be null or blank");
        }
        Objects.requireNonNull(rawValue, "rawValue must not be null");
        Objects.requireNonNull(sourceLayer, "sourceLayer must not be null");
    }
}
