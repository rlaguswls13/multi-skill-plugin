package com.msp.fmt.jsontransform;

import java.util.Map;
import java.util.Objects;

/**
 * A single declarative step in a {@link TransformSpec} pipeline.
 */
public record TransformOperation(Type type, Map<String, Object> spec) {

    public enum Type {
        SHIFT,
        DEFAULT,
        REMOVE;

        public static Type fromName(String name) {
            if (name == null) {
                throw new TransformException("Operation name must not be null");
            }
            return switch (name.trim().toLowerCase()) {
                case "shift" -> SHIFT;
                case "default", "defaults" -> DEFAULT;
                case "remove" -> REMOVE;
                default -> throw new TransformException("Unsupported transform operation: '" + name + "'");
            };
        }
    }

    public TransformOperation {
        Objects.requireNonNull(type, "type must not be null");
        Objects.requireNonNull(spec, "spec must not be null");
    }
}
