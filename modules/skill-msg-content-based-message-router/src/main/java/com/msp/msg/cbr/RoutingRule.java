package com.msp.msg.cbr;

import java.util.Objects;
import java.util.function.Predicate;

/**
 * Priority-ordered routing rule mapping a {@link RoutableMessage} predicate to a target channel.
 * Lower {@code priority} values are evaluated first.
 */
public record RoutingRule(
        String ruleId,
        int priority,
        String targetChannel,
        Predicate<RoutableMessage> predicate
) {
    public RoutingRule {
        if (ruleId == null || ruleId.isBlank()) {
            throw new IllegalArgumentException("ruleId must not be blank");
        }
        if (targetChannel == null || targetChannel.isBlank()) {
            throw new IllegalArgumentException("targetChannel must not be blank");
        }
        Objects.requireNonNull(predicate, "predicate must not be null");
    }
}
