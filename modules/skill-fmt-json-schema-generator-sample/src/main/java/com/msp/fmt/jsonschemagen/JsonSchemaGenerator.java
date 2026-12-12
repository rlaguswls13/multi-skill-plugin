package com.msp.fmt.jsonschemagen;

import java.math.BigDecimal;
import java.math.BigInteger;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

/**
 * Zero-dependency Draft 2020-12 JSON Schema generator inferred from one or multiple
 * sample {@link Map}/{@link List}/scalar documents in pure Java 21.
 *
 * <p>Automatically detects:
 * <ul>
 *   <li>{@code type} (with {@code integer} + {@code number} widening to {@code number})</li>
 *   <li>{@code nullable} and Draft 2020-12 nullable type unions (e.g. {@code ["string", "null"]})</li>
 *   <li>{@code properties} merged recursively across all object samples</li>
 *   <li>{@code required} containing keys present in every non-null object sample</li>
 *   <li>{@code items} merged across all array elements</li>
 * </ul>
 */
public final class JsonSchemaGenerator {

    public static final String DRAFT_2020_12 = "https://json-schema.org/draft/2020-12/schema";

    private JsonSchemaGenerator() {
    }

    /**
     * Infers a Draft 2020-12 JSON Schema from a single sample document.
     */
    public static Map<String, Object> generate(Object sample) {
        return generate(Collections.singletonList(sample), SchemaOptions.defaults());
    }

    /**
     * Infers a unified Draft 2020-12 JSON Schema from multiple sample documents.
     */
    public static Map<String, Object> generate(List<?> samples) {
        return generate(samples, SchemaOptions.defaults());
    }

    /**
     * Infers a unified Draft 2020-12 JSON Schema from multiple sample documents using custom options.
     */
    public static Map<String, Object> generate(List<?> samples, SchemaOptions options) {
        Objects.requireNonNull(samples, "samples must not be null");
        Objects.requireNonNull(options, "options must not be null");
        if (samples.isEmpty()) {
            throw new IllegalArgumentException("At least one sample document is required");
        }

        Accumulator root = new Accumulator();
        for (Object sample : samples) {
            root.observe(sample);
        }

        Map<String, Object> schema = new LinkedHashMap<>();
        if (options.includeSchemaUri()) {
            schema.put("$schema", DRAFT_2020_12);
        }
        if (options.title() != null && !options.title().isBlank()) {
            schema.put("title", options.title());
        }
        schema.putAll(root.toSchema(options));
        return schema;
    }

    private static final class Accumulator {
        private final Set<String> types = new LinkedHashSet<>();
        private boolean sawNull;
        private int objectSampleCount;
        private final Map<String, Accumulator> properties = new LinkedHashMap<>();
        private final Map<String, Integer> propertyPresenceCounts = new LinkedHashMap<>();
        private boolean sawArray;
        private Accumulator itemAccumulator;

        void observe(Object value) {
            if (value == null) {
                sawNull = true;
                types.add("null");
                return;
            }
            if (value instanceof Boolean) {
                types.add("boolean");
            } else if (value instanceof Byte || value instanceof Short
                    || value instanceof Integer || value instanceof Long
                    || value instanceof BigInteger) {
                types.add("integer");
            } else if (value instanceof Float || value instanceof Double || value instanceof BigDecimal) {
                types.add("number");
            } else if (value instanceof String) {
                types.add("string");
            } else if (value instanceof List<?> list) {
                types.add("array");
                sawArray = true;
                if (itemAccumulator == null) {
                    itemAccumulator = new Accumulator();
                }
                for (Object elem : list) {
                    itemAccumulator.observe(elem);
                }
            } else if (value instanceof Map<?, ?> map) {
                types.add("object");
                objectSampleCount++;
                for (Map.Entry<?, ?> entry : map.entrySet()) {
                    String key = String.valueOf(entry.getKey());
                    properties.computeIfAbsent(key, k -> new Accumulator()).observe(entry.getValue());
                    propertyPresenceCounts.merge(key, 1, Integer::sum);
                }
            } else {
                throw new IllegalArgumentException("Unsupported sample value type: " + value.getClass().getName());
            }
        }

        Map<String, Object> toSchema(SchemaOptions options) {
            Map<String, Object> out = new LinkedHashMap<>();
            if (types.isEmpty()) {
                return out;
            }

            // Widen integer + number -> number
            Set<String> normalized = new LinkedHashSet<>(types);
            if (normalized.contains("integer") && normalized.contains("number")) {
                normalized.remove("integer");
            }

            // Place "null" at the end if multiple types exist
            List<String> orderedTypes = new ArrayList<>();
            for (String t : normalized) {
                if (!"null".equals(t)) {
                    orderedTypes.add(t);
                }
            }
            if (normalized.contains("null")) {
                orderedTypes.add("null");
            }

            if (orderedTypes.size() == 1) {
                out.put("type", orderedTypes.get(0));
            } else {
                out.put("type", orderedTypes);
            }

            if (sawNull) {
                out.put("nullable", Boolean.TRUE);
            }

            if (normalized.contains("object")) {
                Map<String, Object> propsSchema = new LinkedHashMap<>();
                List<String> required = new ArrayList<>();
                for (Map.Entry<String, Accumulator> entry : properties.entrySet()) {
                    String key = entry.getKey();
                    propsSchema.put(key, entry.getValue().toSchema(options));
                    if (propertyPresenceCounts.getOrDefault(key, 0) == objectSampleCount) {
                        required.add(key);
                    }
                }
                out.put("properties", propsSchema);
                if (!required.isEmpty()) {
                    out.put("required", required);
                }
                if (options.additionalProperties() != null) {
                    out.put("additionalProperties", options.additionalProperties());
                }
            }

            if (sawArray) {
                if (itemAccumulator == null || itemAccumulator.types.isEmpty()) {
                    out.put("items", new LinkedHashMap<>());
                } else {
                    out.put("items", itemAccumulator.toSchema(options));
                }
            }

            return out;
        }
    }
}
