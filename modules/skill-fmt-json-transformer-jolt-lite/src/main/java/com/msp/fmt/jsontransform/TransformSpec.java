package com.msp.fmt.jsontransform;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * Immutable ordered chain of declarative JSON transform operations ({@code shift}, {@code default}, {@code remove}).
 */
public final class TransformSpec {

    private final List<TransformOperation> operations;

    private TransformSpec(List<TransformOperation> operations) {
        this.operations = List.copyOf(operations);
    }

    public List<TransformOperation> operations() {
        return operations;
    }

    public static Builder builder() {
        return new Builder();
    }

    /**
     * Parses a Jolt-style list of operation maps:
     * {@code [{"operation": "shift", "spec": {...}}, {"operation": "default", "spec": {...}}, ...]}.
     */
    @SuppressWarnings("unchecked")
    public static TransformSpec fromList(List<Map<String, Object>> specList) {
        Objects.requireNonNull(specList, "specList must not be null");
        Builder builder = builder();
        for (Map<String, Object> entry : specList) {
            if (entry == null) {
                throw new TransformException("Operation entry must not be null");
            }
            Object opObj = entry.get("operation");
            if (!(opObj instanceof String opName)) {
                throw new TransformException("Each transform step must have a string 'operation' field");
            }
            Object specObj = entry.get("spec");
            if (!(specObj instanceof Map<?, ?> specMap)) {
                throw new TransformException("Each transform step must have a map 'spec' field");
            }
            builder.add(new TransformOperation(
                    TransformOperation.Type.fromName(opName),
                    (Map<String, Object>) specMap));
        }
        return builder.build();
    }

    public static final class Builder {
        private final List<TransformOperation> operations = new ArrayList<>();

        public Builder shift(Map<String, Object> spec) {
            return add(new TransformOperation(TransformOperation.Type.SHIFT, spec));
        }

        public Builder defaults(Map<String, Object> spec) {
            return add(new TransformOperation(TransformOperation.Type.DEFAULT, spec));
        }

        public Builder remove(Map<String, Object> spec) {
            return add(new TransformOperation(TransformOperation.Type.REMOVE, spec));
        }

        public Builder add(TransformOperation operation) {
            operations.add(Objects.requireNonNull(operation, "operation must not be null"));
            return this;
        }

        public TransformSpec build() {
            return new TransformSpec(operations);
        }
    }
}
