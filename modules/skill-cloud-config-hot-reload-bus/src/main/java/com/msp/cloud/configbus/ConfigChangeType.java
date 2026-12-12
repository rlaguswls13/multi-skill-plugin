package com.msp.cloud.configbus;

/**
 * Type of change detected between two consecutive configuration snapshots.
 */
public enum ConfigChangeType {
    ADDED,
    MODIFIED,
    REMOVED
}
