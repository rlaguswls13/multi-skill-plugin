package com.msp.cloud.featureflag;

/**
 * Supported comparison operators for feature flag attribute targeting conditions.
 */
public enum RuleOperator {
    EQUALS,
    NOT_EQUALS,
    IN,
    NOT_IN,
    CONTAINS,
    STARTS_WITH,
    ENDS_WITH,
    GREATER_THAN,
    LESS_THAN
}
