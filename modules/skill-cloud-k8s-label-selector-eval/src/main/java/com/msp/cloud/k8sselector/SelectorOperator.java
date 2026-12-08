package com.msp.cloud.k8sselector;

/**
 * Supported Kubernetes label selector operators.
 */
public enum SelectorOperator {
    EQUALS,
    NOT_EQUALS,
    IN,
    NOT_IN,
    EXISTS,
    DOES_NOT_EXIST
}
