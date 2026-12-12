package com.msp.conc.wfq;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.HashMap;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;

/**
 * Thread-safe multi-tenant Weighted Fair Queueing (WFQ) virtual finish-time scheduler.
 *
 * <p>Each enqueued task in flow {@code i} with weight {@code w_i} and task {@code cost} is assigned:
 * <pre>
 *   virtualStart  = max(virtualTime, flow.lastFinishTime)
 *   virtualFinish = virtualStart + (cost / w_i)
 * </pre>
 * Dispatching always selects the head task with the minimum {@code virtualFinish}, guaranteeing
 * proportional throughput fairness across tenants while preventing idle flows from hoarding credits.
 *
 * @param <T> task payload type
 */
public final class WeightedFairQueueScheduler<T> {

    private record QueuedTask<T>(String flowId, T payload, double cost, double virtualFinishTime, long sequence) {
    }

    private static final class FlowState<T> {
        final String flowId;
        double weight;
        double lastFinishTime;
        final Deque<QueuedTask<T>> queue = new ArrayDeque<>();

        FlowState(String flowId, double weight) {
            this.flowId = flowId;
            this.weight = weight;
        }
    }

    private final Map<String, FlowState<T>> flows = new HashMap<>();
    private double virtualTime;
    private long nextSequence;
    private int totalPending;
    private long totalEnqueued;
    private long totalDispatched;

    /**
     * Registers a new tenant/flow with a positive weight.
     */
    public synchronized void registerFlow(String flowId, double weight) {
        validateFlowId(flowId);
        validatePositive(weight, "weight");
        if (flows.containsKey(flowId)) {
            throw new IllegalArgumentException("Flow already registered: " + flowId);
        }
        flows.put(flowId, new FlowState<>(flowId, weight));
    }

    /**
     * Updates the weight of an existing flow. Applies to subsequent enqueued tasks.
     */
    public synchronized void updateWeight(String flowId, double weight) {
        validateFlowId(flowId);
        validatePositive(weight, "weight");
        FlowState<T> flow = requireFlow(flowId);
        flow.weight = weight;
    }

    /**
     * Removes a flow and discards any pending tasks belonging to it.
     *
     * @return number of discarded pending tasks
     */
    public synchronized int removeFlow(String flowId) {
        validateFlowId(flowId);
        FlowState<T> removed = flows.remove(flowId);
        if (removed == null) {
            return 0;
        }
        int discarded = removed.queue.size();
        totalPending -= discarded;
        return discarded;
    }

    /**
     * Enqueues a unit-cost ({@code cost = 1.0}) task into the specified flow.
     */
    public synchronized double enqueue(String flowId, T payload) {
        return enqueue(flowId, payload, 1.0);
    }

    /**
     * Enqueues a task with explicit {@code cost} into the specified flow.
     *
     * @return computed virtual finish time assigned to the task
     */
    public synchronized double enqueue(String flowId, T payload, double cost) {
        validateFlowId(flowId);
        Objects.requireNonNull(payload, "payload must not be null");
        validatePositive(cost, "cost");
        FlowState<T> flow = requireFlow(flowId);

        double virtualStart = Math.max(virtualTime, flow.lastFinishTime);
        double virtualFinish = virtualStart + (cost / flow.weight);
        flow.lastFinishTime = virtualFinish;

        flow.queue.addLast(new QueuedTask<>(flowId, payload, cost, virtualFinish, nextSequence++));
        totalPending++;
        totalEnqueued++;
        return virtualFinish;
    }

    /**
     * Polls the next task payload with the smallest virtual finish time.
     */
    public synchronized Optional<T> poll() {
        return pollEntry().map(WfqEntry::payload);
    }

    /**
     * Polls the next task entry (including flow ID, cost, and virtual finish time).
     */
    public synchronized Optional<WfqEntry<T>> pollEntry() {
        FlowState<T> bestFlow = null;
        QueuedTask<T> bestTask = null;

        for (FlowState<T> flow : flows.values()) {
            QueuedTask<T> head = flow.queue.peekFirst();
            if (head == null) {
                continue;
            }
            if (bestTask == null
                    || head.virtualFinishTime() < bestTask.virtualFinishTime()
                    || (head.virtualFinishTime() == bestTask.virtualFinishTime()
                        && head.sequence() < bestTask.sequence())) {
                bestTask = head;
                bestFlow = flow;
            }
        }

        if (bestFlow == null || bestTask == null) {
            return Optional.empty();
        }

        bestFlow.queue.pollFirst();
        totalPending--;
        totalDispatched++;
        virtualTime = Math.max(virtualTime, bestTask.virtualFinishTime());

        return Optional.of(new WfqEntry<>(
                bestTask.flowId(),
                bestTask.payload(),
                bestTask.cost(),
                bestTask.virtualFinishTime()
        ));
    }

    public synchronized int pendingCount() {
        return totalPending;
    }

    public synchronized int pendingCount(String flowId) {
        FlowState<T> flow = flows.get(flowId);
        return flow == null ? 0 : flow.queue.size();
    }

    public synchronized double virtualTime() {
        return virtualTime;
    }

    public synchronized WfqSnapshot snapshot() {
        int active = 0;
        for (FlowState<T> flow : flows.values()) {
            if (!flow.queue.isEmpty()) {
                active++;
            }
        }
        return new WfqSnapshot(flows.size(), active, totalPending, virtualTime, totalEnqueued, totalDispatched);
    }

    private FlowState<T> requireFlow(String flowId) {
        FlowState<T> flow = flows.get(flowId);
        if (flow == null) {
            throw new IllegalArgumentException("Unknown flow: " + flowId);
        }
        return flow;
    }

    private static void validateFlowId(String flowId) {
        if (flowId == null || flowId.isBlank()) {
            throw new IllegalArgumentException("flowId must not be null or blank");
        }
    }

    private static void validatePositive(double value, String name) {
        if (!Double.isFinite(value) || value <= 0.0) {
            throw new IllegalArgumentException(name + " must be > 0, got: " + value);
        }
    }
}
