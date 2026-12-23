package com.msp.obs.loglevel;

import java.util.Map;
import java.util.Objects;
import java.util.TreeMap;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Thread-safe hierarchical dynamic log-level switcher (exact match -> parent dot prefix -> root).
 */
public final class DynamicLogLevelSwitcher {

    public enum Level {
        TRACE, DEBUG, INFO, WARN, ERROR, OFF
    }

    private volatile Level rootLevel;
    private final ConcurrentHashMap<String, Level> overrides = new ConcurrentHashMap<>();

    public DynamicLogLevelSwitcher(Level rootLevel) {
        this.rootLevel = Objects.requireNonNull(rootLevel, "rootLevel must not be null");
    }

    public void setRootLevel(Level level) {
        this.rootLevel = Objects.requireNonNull(level, "level must not be null");
    }

    public void setLevel(String loggerName, Level level) {
        Objects.requireNonNull(loggerName, "loggerName must not be null");
        Objects.requireNonNull(level, "level must not be null");
        overrides.put(loggerName, level);
    }

    public void clearLevel(String loggerName) {
        overrides.remove(Objects.requireNonNull(loggerName, "loggerName must not be null"));
    }

    public Level effectiveLevel(String loggerName) {
        Objects.requireNonNull(loggerName, "loggerName must not be null");
        String current = loggerName;
        while (!current.isEmpty()) {
            Level found = overrides.get(current);
            if (found != null) {
                return found;
            }
            int dot = current.lastIndexOf('.');
            if (dot < 0) {
                break;
            }
            current = current.substring(0, dot);
        }
        return rootLevel;
    }

    public boolean isEnabled(String loggerName, Level level) {
        Objects.requireNonNull(level, "level must not be null");
        Level eff = effectiveLevel(loggerName);
        return eff != Level.OFF && level.ordinal() >= eff.ordinal();
    }

    public Map<String, Level> snapshot() {
        return new TreeMap<>(overrides);
    }
}
