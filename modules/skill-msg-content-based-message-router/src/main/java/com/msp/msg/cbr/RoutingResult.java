package com.msp.msg.cbr;

import java.util.List;

/**
 * Outcome of evaluating and/or dispatching a {@link RoutableMessage}.
 */
public record RoutingResult(
        String messageId,
        List<String> matchedChannels,
        List<String> matchedRuleIds,
        boolean usedFallback,
        boolean sentToDeadLetter
) {
    public RoutingResult {
        matchedChannels = List.copyOf(matchedChannels);
        matchedRuleIds = List.copyOf(matchedRuleIds);
    }

    public boolean routed() {
        return !matchedChannels.isEmpty();
    }
}
