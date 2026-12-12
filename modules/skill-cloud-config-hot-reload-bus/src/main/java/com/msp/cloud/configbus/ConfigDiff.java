package com.msp.cloud.configbus;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;

/**
 * Immutable diff between two consecutive configuration snapshots.
 *
 * @param version monotonically increasing snapshot version associated with this diff
 * @param changes unmodifiable map of {@code key -> ConfigChange}
 */
public record ConfigDiff(long version, Map<String, ConfigChange> changes) {

    public ConfigDiff {
        Objects.requireNonNull(changes, "changes must not be null");
        changes = Collections.unmodifiableMap(new LinkedHashMap<>(changes));
    }

    public boolean isEmpty() {
        return changes.isEmpty();
    }

    public Map<String, ConfigChange> added() {
        return filterByType(ConfigChangeType.ADDED);
    }

    public Map<String, ConfigChange> modified() {
        return filterByType(ConfigChangeType.MODIFIED);
    }

    public Map<String, ConfigChange> removed() {
        return filterByType(ConfigChangeType.REMOVED);
    }

    /**
     * Returns a new {@link ConfigDiff} containing only changes whose key starts with {@code prefix}.
     */
    public ConfigDiff filterByPrefix(String prefix) {
        Objects.requireNonNull(prefix, "prefix must not be null");
        if (prefix.isEmpty()) {
            return this;
        }
        Map<String, ConfigChange> filtered = new LinkedHashMap<>();
        for (Map.Entry<String, ConfigChange> entry : changes.entrySet()) {
            if (entry.getKey().startsWith(prefix)) {
                filtered.put(entry.getKey(), entry.getValue());
            }
        }
        return new ConfigDiff(version, filtered);
    }

    private Map<String, ConfigChange> filterByType(ConfigChangeType target) {
        Map<String, ConfigChange> result = new LinkedHashMap<>();
        for (Map.Entry<String, ConfigChange> entry : changes.entrySet()) {
            if (entry.getValue().type() == target) {
                result.put(entry.getKey(), entry.getValue());
            }
        }
        return Collections.unmodifiableMap(result);
    }
}
