package com.msp.cloud.layeredconfig;

import java.io.IOException;
import java.io.Reader;
import java.io.StringReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.Collections;
import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Properties;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Immutable multi-layer priority configuration resolver ({@code DEFAULT < FILE < ENV < OVERRIDE})
 * with typed getters, provenance tracking, and fail-fast required key validation.
 */
public final class LayeredConfig {

    private static final Pattern SHORT_DURATION = Pattern.compile("^([+-]?\\d+)(ns|ms|s|m|h|d)$", Pattern.CASE_INSENSITIVE);
    private static final ConfigLayer[] PRECEDENCE_DESC = {
            ConfigLayer.OVERRIDE, ConfigLayer.ENV, ConfigLayer.FILE, ConfigLayer.DEFAULT
    };

    private final Map<ConfigLayer, Map<String, String>> layers;
    private final Map<String, ConfigValue> effective;

    private LayeredConfig(EnumMap<ConfigLayer, Map<String, String>> rawLayers) {
        EnumMap<ConfigLayer, Map<String, String>> frozenLayers = new EnumMap<>(ConfigLayer.class);
        for (ConfigLayer layer : ConfigLayer.values()) {
            Map<String, String> map = rawLayers.getOrDefault(layer, Map.of());
            frozenLayers.put(layer, Collections.unmodifiableMap(new LinkedHashMap<>(map)));
        }
        this.layers = Collections.unmodifiableMap(frozenLayers);

        Map<String, ConfigValue> resolved = new LinkedHashMap<>();
        // Apply lowest priority -> highest priority so highest wins
        for (ConfigLayer layer : ConfigLayer.values()) {
            for (Map.Entry<String, String> entry : frozenLayers.get(layer).entrySet()) {
                resolved.put(entry.getKey(), new ConfigValue(entry.getKey(), entry.getValue(), layer));
            }
        }
        this.effective = Collections.unmodifiableMap(resolved);
    }

    public static Builder builder() {
        return new Builder();
    }

    public Optional<ConfigValue> get(String key) {
        validateKey(key);
        return Optional.ofNullable(effective.get(key));
    }

    public boolean containsKey(String key) {
        validateKey(key);
        return effective.containsKey(key);
    }

    public Optional<ConfigLayer> getSourceLayer(String key) {
        return get(key).map(ConfigValue::sourceLayer);
    }

    /**
     * Returns all values defined for {@code key} across layers, ordered from highest priority
     * ({@link ConfigLayer#OVERRIDE}) to lowest ({@link ConfigLayer#DEFAULT}).
     */
    public List<ConfigValue> getProvenance(String key) {
        validateKey(key);
        List<ConfigValue> trace = new ArrayList<>();
        for (ConfigLayer layer : PRECEDENCE_DESC) {
            String value = layers.get(layer).get(key);
            if (value != null) {
                trace.add(new ConfigValue(key, value, layer));
            }
        }
        return Collections.unmodifiableList(trace);
    }

    public Map<String, ConfigValue> allEffectiveValues() {
        return effective;
    }

    /**
     * Fails fast if any of the required keys are missing or blank across all layers.
     */
    public void validateRequired(String... keys) {
        Objects.requireNonNull(keys, "keys must not be null");
        validateRequired(Arrays.asList(keys));
    }

    /**
     * Fails fast if any of the required keys are missing or blank across all layers.
     */
    public void validateRequired(Collection<String> keys) {
        Objects.requireNonNull(keys, "keys must not be null");
        Set<String> missing = new LinkedHashSet<>();
        for (String key : keys) {
            validateKey(key);
            ConfigValue cv = effective.get(key);
            if (cv == null || cv.rawValue().isBlank()) {
                missing.add(key);
            }
        }
        if (!missing.isEmpty()) {
            throw new MissingConfigException(missing);
        }
    }

    public String getString(String key) {
        return require(key).rawValue();
    }

    public String getString(String key, String defaultValue) {
        return get(key).map(ConfigValue::rawValue).orElse(defaultValue);
    }

    public int getInt(String key) {
        ConfigValue cv = require(key);
        try {
            return Integer.parseInt(cv.rawValue().trim());
        } catch (NumberFormatException ex) {
            throw new ConfigConversionException(key, cv.rawValue(), cv.sourceLayer(), "int", ex);
        }
    }

    public int getInt(String key, int defaultValue) {
        return get(key).map(cv -> {
            try {
                return Integer.parseInt(cv.rawValue().trim());
            } catch (NumberFormatException ex) {
                throw new ConfigConversionException(key, cv.rawValue(), cv.sourceLayer(), "int", ex);
            }
        }).orElse(defaultValue);
    }

    public long getLong(String key) {
        ConfigValue cv = require(key);
        try {
            return Long.parseLong(cv.rawValue().trim());
        } catch (NumberFormatException ex) {
            throw new ConfigConversionException(key, cv.rawValue(), cv.sourceLayer(), "long", ex);
        }
    }

    public long getLong(String key, long defaultValue) {
        return get(key).map(cv -> {
            try {
                return Long.parseLong(cv.rawValue().trim());
            } catch (NumberFormatException ex) {
                throw new ConfigConversionException(key, cv.rawValue(), cv.sourceLayer(), "long", ex);
            }
        }).orElse(defaultValue);
    }

    public double getDouble(String key) {
        ConfigValue cv = require(key);
        try {
            return Double.parseDouble(cv.rawValue().trim());
        } catch (NumberFormatException ex) {
            throw new ConfigConversionException(key, cv.rawValue(), cv.sourceLayer(), "double", ex);
        }
    }

    public double getDouble(String key, double defaultValue) {
        return get(key).map(cv -> {
            try {
                return Double.parseDouble(cv.rawValue().trim());
            } catch (NumberFormatException ex) {
                throw new ConfigConversionException(key, cv.rawValue(), cv.sourceLayer(), "double", ex);
            }
        }).orElse(defaultValue);
    }

    public boolean getBoolean(String key) {
        ConfigValue cv = require(key);
        return parseBooleanStrict(cv);
    }

    public boolean getBoolean(String key, boolean defaultValue) {
        return get(key).map(LayeredConfig::parseBooleanStrict).orElse(defaultValue);
    }

    public Duration getDuration(String key) {
        ConfigValue cv = require(key);
        try {
            return parseDuration(cv.rawValue());
        } catch (IllegalArgumentException ex) {
            throw new ConfigConversionException(key, cv.rawValue(), cv.sourceLayer(), "Duration", ex);
        }
    }

    public Duration getDuration(String key, Duration defaultValue) {
        return get(key).map(cv -> {
            try {
                return parseDuration(cv.rawValue());
            } catch (IllegalArgumentException ex) {
                throw new ConfigConversionException(key, cv.rawValue(), cv.sourceLayer(), "Duration", ex);
            }
        }).orElse(defaultValue);
    }

    /**
     * Parses both human-friendly durations ({@code 500ms}, {@code 30s}, {@code 5m}, {@code 2h}, {@code 1d}, {@code 100ns})
     * and ISO-8601 durations ({@code PT30S}, {@code PT1H30M}).
     */
    public static Duration parseDuration(String raw) {
        if (raw == null || raw.isBlank()) {
            throw new IllegalArgumentException("Duration string must not be null or blank");
        }
        String trimmed = raw.trim();
        Matcher m = SHORT_DURATION.matcher(trimmed);
        if (m.matches()) {
            long amount = Long.parseLong(m.group(1));
            String unit = m.group(2).toLowerCase(Locale.ROOT);
            return switch (unit) {
                case "ns" -> Duration.ofNanos(amount);
                case "ms" -> Duration.ofMillis(amount);
                case "s" -> Duration.ofSeconds(amount);
                case "m" -> Duration.ofMinutes(amount);
                case "h" -> Duration.ofHours(amount);
                case "d" -> Duration.ofDays(amount);
                default -> throw new IllegalArgumentException("Unsupported duration unit: " + unit);
            };
        }
        try {
            return Duration.parse(trimmed);
        } catch (DateTimeParseException ex) {
            throw new IllegalArgumentException("Invalid duration format: '" + raw + "'", ex);
        }
    }

    private ConfigValue require(String key) {
        validateKey(key);
        ConfigValue cv = effective.get(key);
        if (cv == null) {
            throw new MissingConfigException(key);
        }
        return cv;
    }

    private static boolean parseBooleanStrict(ConfigValue cv) {
        String normalized = cv.rawValue().trim().toLowerCase(Locale.ROOT);
        return switch (normalized) {
            case "true", "yes", "on", "1" -> true;
            case "false", "no", "off", "0" -> false;
            default -> throw new ConfigConversionException(cv.key(), cv.rawValue(), cv.sourceLayer(), "boolean", null);
        };
    }

    private static void validateKey(String key) {
        if (key == null || key.isBlank()) {
            throw new IllegalArgumentException("config key must not be null or blank");
        }
    }

    public static final class Builder {
        private final EnumMap<ConfigLayer, Map<String, String>> rawLayers = new EnumMap<>(ConfigLayer.class);

        private Builder() {
            for (ConfigLayer layer : ConfigLayer.values()) {
                rawLayers.put(layer, new LinkedHashMap<>());
            }
        }

        public Builder put(ConfigLayer layer, String key, String value) {
            Objects.requireNonNull(layer, "layer must not be null");
            validateKey(key);
            if (value != null) {
                rawLayers.get(layer).put(key.trim(), value);
            }
            return this;
        }

        public Builder putAll(ConfigLayer layer, Map<String, String> values) {
            Objects.requireNonNull(layer, "layer must not be null");
            Objects.requireNonNull(values, "values must not be null");
            values.forEach((k, v) -> put(layer, k, v));
            return this;
        }

        public Builder putDefaults(Map<String, String> values) {
            return putAll(ConfigLayer.DEFAULT, values);
        }

        public Builder putFile(Map<String, String> values) {
            return putAll(ConfigLayer.FILE, values);
        }

        public Builder putFileProperties(String propertiesContent) {
            Objects.requireNonNull(propertiesContent, "propertiesContent must not be null");
            Properties props = new Properties();
            try (Reader reader = new StringReader(propertiesContent)) {
                props.load(reader);
            } catch (IOException ex) {
                throw new IllegalArgumentException("Failed to parse properties content", ex);
            }
            for (String name : props.stringPropertyNames()) {
                put(ConfigLayer.FILE, name, props.getProperty(name));
            }
            return this;
        }

        public Builder putFileProperties(Path path) throws IOException {
            Objects.requireNonNull(path, "path must not be null");
            Properties props = new Properties();
            try (Reader reader = Files.newBufferedReader(path, StandardCharsets.UTF_8)) {
                props.load(reader);
            }
            for (String name : props.stringPropertyNames()) {
                put(ConfigLayer.FILE, name, props.getProperty(name));
            }
            return this;
        }

        public Builder putEnv(Map<String, String> values) {
            return putAll(ConfigLayer.ENV, values);
        }

        /**
         * Imports environment variables matching {@code prefix} (e.g. {@code "APP_"}),
         * stripping the prefix and converting {@code _} to {@code .} in lowercase
         * (e.g. {@code APP_DB_PORT=5432} -> {@code db.port=5432}).
         */
        public Builder putEnvWithPrefix(Map<String, String> env, String prefix) {
            Objects.requireNonNull(env, "env must not be null");
            Objects.requireNonNull(prefix, "prefix must not be null");
            for (Map.Entry<String, String> entry : env.entrySet()) {
                String k = entry.getKey();
                if (k != null && k.startsWith(prefix) && k.length() > prefix.length()) {
                    String normalized = k.substring(prefix.length())
                            .toLowerCase(Locale.ROOT)
                            .replace('_', '.');
                    put(ConfigLayer.ENV, normalized, entry.getValue());
                }
            }
            return this;
        }

        public Builder putOverrides(Map<String, String> values) {
            return putAll(ConfigLayer.OVERRIDE, values);
        }

        public LayeredConfig build() {
            return new LayeredConfig(rawLayers);
        }
    }
}
