package com.msp.test.pairwise;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Objects;

/**
 * Represents a single test parameter (factor) and its discrete domain of values.
 *
 * @param name   unique non-blank parameter name
 * @param values non-empty immutable list of allowed values for this parameter
 */
public record ParameterFactor(String name, List<Object> values) {

    public ParameterFactor {
        if (name == null || name.isBlank()) {
            throw new IllegalArgumentException("Factor name must not be null or blank");
        }
        Objects.requireNonNull(values, "Factor values must not be null");
        if (values.isEmpty()) {
            throw new IllegalArgumentException("Factor '" + name + "' must have at least one value");
        }
        values = Collections.unmodifiableList(new ArrayList<>(values));
    }

    /**
     * Convenience factory for creating a {@code ParameterFactor} from varargs values.
     */
    public static ParameterFactor of(String name, Object... values) {
        Objects.requireNonNull(values, "values must not be null");
        List<Object> list = new ArrayList<>(values.length);
        Collections.addAll(list, values);
        return new ParameterFactor(name, list);
    }

    /**
     * Convenience factory for creating a {@code ParameterFactor} from any typed {@link List}.
     */
    public static ParameterFactor ofList(String name, List<?> values) {
        Objects.requireNonNull(values, "values must not be null");
        return new ParameterFactor(name, new ArrayList<>(values));
    }
}
