package com.msp.cloud.featureflag;

import java.math.BigDecimal;
import java.util.List;
import java.util.Objects;

/**
 * A single attribute predicate evaluated against an {@link EvaluationContext}.
 */
public record AttributeCondition(String attribute, RuleOperator operator, List<String> values) {

    public AttributeCondition {
        if (attribute == null || attribute.isBlank()) {
            throw new IllegalArgumentException("attribute must not be null or blank");
        }
        Objects.requireNonNull(operator, "operator must not be null");
        Objects.requireNonNull(values, "values must not be null");
        if (values.isEmpty()) {
            throw new IllegalArgumentException("values must not be empty");
        }
        values = List.copyOf(values);
    }

    public static AttributeCondition equalsTo(String attribute, String value) {
        return new AttributeCondition(attribute, RuleOperator.EQUALS, List.of(value));
    }

    public static AttributeCondition notEquals(String attribute, String value) {
        return new AttributeCondition(attribute, RuleOperator.NOT_EQUALS, List.of(value));
    }

    public static AttributeCondition in(String attribute, List<String> values) {
        return new AttributeCondition(attribute, RuleOperator.IN, values);
    }

    public static AttributeCondition notIn(String attribute, List<String> values) {
        return new AttributeCondition(attribute, RuleOperator.NOT_IN, values);
    }

    public static AttributeCondition contains(String attribute, String substring) {
        return new AttributeCondition(attribute, RuleOperator.CONTAINS, List.of(substring));
    }

    public static AttributeCondition startsWith(String attribute, String prefix) {
        return new AttributeCondition(attribute, RuleOperator.STARTS_WITH, List.of(prefix));
    }

    public static AttributeCondition endsWith(String attribute, String suffix) {
        return new AttributeCondition(attribute, RuleOperator.ENDS_WITH, List.of(suffix));
    }

    public static AttributeCondition greaterThan(String attribute, String numericValue) {
        return new AttributeCondition(attribute, RuleOperator.GREATER_THAN, List.of(numericValue));
    }

    public static AttributeCondition lessThan(String attribute, String numericValue) {
        return new AttributeCondition(attribute, RuleOperator.LESS_THAN, List.of(numericValue));
    }

    public boolean matches(EvaluationContext context) {
        Objects.requireNonNull(context, "context must not be null");
        String actual = context.attribute(attribute);
        if (actual == null) {
            return operator == RuleOperator.NOT_EQUALS || operator == RuleOperator.NOT_IN;
        }
        return switch (operator) {
            case EQUALS -> actual.equals(values.get(0));
            case NOT_EQUALS -> !actual.equals(values.get(0));
            case IN -> values.contains(actual);
            case NOT_IN -> !values.contains(actual);
            case CONTAINS -> actual.contains(values.get(0));
            case STARTS_WITH -> actual.startsWith(values.get(0));
            case ENDS_WITH -> actual.endsWith(values.get(0));
            case GREATER_THAN -> compareNumeric(actual, values.get(0)) > 0;
            case LESS_THAN -> compareNumeric(actual, values.get(0)) < 0;
        };
    }

    private static int compareNumeric(String actual, String target) {
        try {
            return new BigDecimal(actual.trim()).compareTo(new BigDecimal(target.trim()));
        } catch (NumberFormatException ex) {
            return Integer.MIN_VALUE;
        }
    }
}
