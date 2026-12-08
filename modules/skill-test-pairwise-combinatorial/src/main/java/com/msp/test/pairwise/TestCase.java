package com.msp.test.pairwise;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;

/**
 * Immutable combinatorial test case mapping each parameter name to its selected value.
 *
 * @param assignments ordered parameter-name to value map
 */
public record TestCase(Map<String, Object> assignments) {

    public TestCase {
        Objects.requireNonNull(assignments, "assignments must not be null");
        assignments = Collections.unmodifiableMap(new LinkedHashMap<>(assignments));
    }

    /**
     * Returns the assigned value for the given parameter name.
     */
    public Object get(String parameterName) {
        return assignments.get(parameterName);
    }

    /**
     * Returns the string representation of the assigned value for the given parameter name.
     */
    public String getAsString(String parameterName) {
        return String.valueOf(assignments.get(parameterName));
    }
}
