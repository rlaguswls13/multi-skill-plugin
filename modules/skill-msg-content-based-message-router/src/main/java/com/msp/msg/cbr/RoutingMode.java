package com.msp.msg.cbr;

/**
 * Rule evaluation strategy for {@link ContentBasedMessageRouter}.
 */
public enum RoutingMode {
    /**
     * Route to the target channel of the highest-priority matching rule only.
     */
    FIRST_MATCH,
    /**
     * Multicast to all target channels whose rules match (deduplicated in priority order).
     */
    ALL_MATCH
}
