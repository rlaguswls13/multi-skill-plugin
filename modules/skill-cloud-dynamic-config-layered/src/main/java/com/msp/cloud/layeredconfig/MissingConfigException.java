package com.msp.cloud.layeredconfig;

import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.Set;

/**
 * Thrown when one or more required configuration keys are absent across all layers.
 */
public class MissingConfigException extends RuntimeException {

    private final Set<String> missingKeys;

    public MissingConfigException(Set<String> missingKeys) {
        super("Missing required configuration keys: " + String.join(", ", missingKeys));
        this.missingKeys = Collections.unmodifiableSet(new LinkedHashSet<>(missingKeys));
    }

    public MissingConfigException(String key) {
        this(Set.of(key));
    }

    public Set<String> missingKeys() {
        return missingKeys;
    }
}
