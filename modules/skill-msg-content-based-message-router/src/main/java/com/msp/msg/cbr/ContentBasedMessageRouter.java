package com.msp.msg.cbr;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.function.Consumer;
import java.util.function.Predicate;

/**
 * Thread-safe dynamic Content-Based Message Router (EIP).
 *
 * <p>Evaluates priority-ordered predicate rules against message headers and payload fields in either
 * {@link RoutingMode#FIRST_MATCH} or {@link RoutingMode#ALL_MATCH} (multicast) mode, with configurable
 * default fallback and dead-letter channels.
 */
public final class ContentBasedMessageRouter {

    private record RegisteredRule(RoutingRule rule, long order) {}

    private final RoutingMode mode;
    private final String defaultChannel;
    private final String deadLetterChannel;
    private final List<RegisteredRule> rules = new ArrayList<>();
    private final Map<String, Consumer<RoutableMessage>> channels = new LinkedHashMap<>();
    private long sequence = 0L;

    private ContentBasedMessageRouter(
            RoutingMode mode,
            String defaultChannel,
            String deadLetterChannel,
            List<RoutingRule> initialRules,
            Map<String, Consumer<RoutableMessage>> initialChannels
    ) {
        this.mode = mode;
        this.defaultChannel = defaultChannel;
        this.deadLetterChannel = deadLetterChannel;
        for (RoutingRule rule : initialRules) {
            addRule(rule);
        }
        this.channels.putAll(initialChannels);
    }

    public static Builder builder() {
        return new Builder();
    }

    public synchronized ContentBasedMessageRouter addRule(RoutingRule rule) {
        Objects.requireNonNull(rule, "rule must not be null");
        for (RegisteredRule existing : rules) {
            if (existing.rule().ruleId().equals(rule.ruleId())) {
                throw new IllegalArgumentException("Duplicate ruleId: " + rule.ruleId());
            }
        }
        rules.add(new RegisteredRule(rule, sequence++));
        rules.sort(Comparator
                .comparingInt((RegisteredRule r) -> r.rule().priority())
                .thenComparingLong(RegisteredRule::order));
        return this;
    }

    public synchronized boolean removeRule(String ruleId) {
        if (ruleId == null || ruleId.isBlank()) {
            return false;
        }
        return rules.removeIf(r -> r.rule().ruleId().equals(ruleId));
    }

    public synchronized ContentBasedMessageRouter registerChannel(String channelName, Consumer<RoutableMessage> handler) {
        if (channelName == null || channelName.isBlank()) {
            throw new IllegalArgumentException("channelName must not be blank");
        }
        Objects.requireNonNull(handler, "handler must not be null");
        channels.put(channelName, handler);
        return this;
    }

    /**
     * Evaluates routing rules without invoking channel handlers (dry-run).
     */
    public synchronized RoutingResult evaluate(RoutableMessage message) {
        Objects.requireNonNull(message, "message must not be null");
        Set<String> matchedChannels = new LinkedHashSet<>();
        List<String> matchedRuleIds = new ArrayList<>();

        for (RegisteredRule entry : rules) {
            RoutingRule rule = entry.rule();
            if (rule.predicate().test(message)) {
                matchedChannels.add(rule.targetChannel());
                matchedRuleIds.add(rule.ruleId());
                if (mode == RoutingMode.FIRST_MATCH) {
                    break;
                }
            }
        }

        if (!matchedChannels.isEmpty()) {
            return new RoutingResult(
                    message.messageId(),
                    new ArrayList<>(matchedChannels),
                    matchedRuleIds,
                    false,
                    false
            );
        }

        if (defaultChannel != null) {
            return new RoutingResult(
                    message.messageId(),
                    List.of(defaultChannel),
                    List.of(),
                    true,
                    false
            );
        }

        if (deadLetterChannel != null) {
            return new RoutingResult(
                    message.messageId(),
                    List.of(deadLetterChannel),
                    List.of(),
                    false,
                    true
            );
        }

        return new RoutingResult(message.messageId(), List.of(), List.of(), false, false);
    }

    /**
     * Evaluates routing rules and dispatches the message to every matched channel that has a registered handler.
     */
    public RoutingResult route(RoutableMessage message) {
        RoutingResult result;
        List<Consumer<RoutableMessage>> handlersToInvoke = new ArrayList<>();
        synchronized (this) {
            result = evaluate(message);
            for (String channel : result.matchedChannels()) {
                Consumer<RoutableMessage> handler = channels.get(channel);
                if (handler != null) {
                    handlersToInvoke.add(handler);
                }
            }
        }
        for (Consumer<RoutableMessage> handler : handlersToInvoke) {
            handler.accept(message);
        }
        return result;
    }

    public synchronized List<RoutingRule> rules() {
        List<RoutingRule> out = new ArrayList<>(rules.size());
        for (RegisteredRule entry : rules) {
            out.add(entry.rule());
        }
        return List.copyOf(out);
    }

    public RoutingMode mode() {
        return mode;
    }

    public static final class Builder {
        private RoutingMode mode = RoutingMode.FIRST_MATCH;
        private String defaultChannel;
        private String deadLetterChannel;
        private final List<RoutingRule> rules = new ArrayList<>();
        private final Map<String, Consumer<RoutableMessage>> channels = new LinkedHashMap<>();

        private Builder() {
        }

        public Builder mode(RoutingMode mode) {
            this.mode = Objects.requireNonNull(mode, "mode must not be null");
            return this;
        }

        public Builder defaultChannel(String defaultChannel) {
            if (defaultChannel == null || defaultChannel.isBlank()) {
                throw new IllegalArgumentException("defaultChannel must not be blank");
            }
            this.defaultChannel = defaultChannel;
            return this;
        }

        public Builder deadLetterChannel(String deadLetterChannel) {
            if (deadLetterChannel == null || deadLetterChannel.isBlank()) {
                throw new IllegalArgumentException("deadLetterChannel must not be blank");
            }
            this.deadLetterChannel = deadLetterChannel;
            return this;
        }

        public Builder rule(String ruleId, int priority, String targetChannel, Predicate<RoutableMessage> predicate) {
            this.rules.add(new RoutingRule(ruleId, priority, targetChannel, predicate));
            return this;
        }

        public Builder channel(String channelName, Consumer<RoutableMessage> handler) {
            if (channelName == null || channelName.isBlank()) {
                throw new IllegalArgumentException("channelName must not be blank");
            }
            this.channels.put(channelName, Objects.requireNonNull(handler, "handler must not be null"));
            return this;
        }

        public ContentBasedMessageRouter build() {
            return new ContentBasedMessageRouter(mode, defaultChannel, deadLetterChannel, rules, channels);
        }
    }
}
