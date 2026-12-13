package com.msp.obs.logdedup;

/**
 * Outcome of evaluating a log key against the rate-limit deduplicator.
 */
public enum DeduplicationDecision {
    EMIT,
    SUPPRESS
}
