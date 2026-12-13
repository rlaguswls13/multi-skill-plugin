package com.msp.sql.indexadvisor;

/**
 * Filter predicate operator category for composite B-Tree index ordering (ESR rule).
 */
public enum PredicateType {
    EQUALITY,
    IN_LIST,
    RANGE,
    LIKE_PREFIX,
    LIKE_WILDCARD,
    IS_NULL
}
