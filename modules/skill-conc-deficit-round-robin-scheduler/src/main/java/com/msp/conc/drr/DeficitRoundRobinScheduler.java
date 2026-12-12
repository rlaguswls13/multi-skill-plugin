package com.msp.conc.drr;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.HashMap;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;

/**
 * Thread-safe Deficit Round-Robin (DRR) scheduler for variable-cost tasks across flows.
 *
 * <p>Each active flow receives its configured {@code quantum} per round added to its
 * {@code deficitCounter}. Tasks are dispatched while {@code head.cost <= deficitCounter}.
 * When a flow cannot afford its head task, it retains its unused deficit and rotates to the back
 * of the active round-robin list. When a flow drains completely, its deficit resets to zero.
 *
 * @param <T> task payload type
 */
public final class DeficitRoundRobinScheduler<T> {

    private static final class FlowState<T> {
        final String flowId;
        long quantum;
        long deficitCounter;
        boolean inActiveList;
        boolean removed;
        final Deque<DrrTask<T>> queue = new ArrayDeque<>();

        FlowState(String flowId, long quantum) {
            this.flowId = flowId;
            this.quantum = quantum;
        }
    }

    private final Map<String, FlowState<T>> flows = new HashMap<>();
    private final Deque<FlowState<T>> activeList = new ArrayDeque<>();
    private FlowState<T> currentFlow;

    private int totalPending;
    private long totalEnqueued;
    private long totalDispatched;
    private long totalCostDispatched;

    /**
     * Registers a new flow with a positive per-round {@code quantum}.
     */
    public synchronized void registerFlow(String flowId, long quantum) {
        validateFlowId(flowId);
        validatePositive(quantum, "quantum");
        if (flows.containsKey(flowId)) {
            throw new IllegalArgumentException("Flow already registered: " + flowId);
        }
        flows.put(flowId, new FlowState<>(flowId, quantum));
    }

    /**
     * Updates the per-round quantum of an existing flow.
     */
    public synchronized void updateQuantum(String flowId, long quantum) {
        validateFlowId(flowId);
        validatePositive(quantum, "quantum");
        requireFlow(flowId).quantum = quantum;
    }

    /**
     * Removes a flow and discards any pending tasks belonging to it.
     *
     * @return number of discarded tasks
     */
    public synchronized int removeFlow(String flowId) {
        validateFlowId(flowId);
        FlowState<T> removed = flows.remove(flowId);
        if (removed == null) {
            return 0;
        }
        int discarded = removed.queue.size();
        removed.queue.clear();
        removed.removed = true;
        removed.inActiveList = false;
        removed.deficitCounter = 0L;
        if (currentFlow == removed) {
            currentFlow = null;
        }
        totalPending -= discarded;
        return discarded;
    }

    /**
     * Enqueues a variable-cost task into the specified flow.
     */
    public synchronized void enqueue(String flowId, T payload, long cost) {
        validateFlowId(flowId);
        Objects.requireNonNull(payload, "payload must not be null");
        validatePositive(cost, "cost");
        FlowState<T> flow = requireFlow(flowId);

        flow.queue.addLast(new DrrTask<>(flowId, payload, cost));
        totalPending++;
        totalEnqueued++;

        if (!flow.inActiveList && currentFlow != flow) {
            flow.deficitCounter = 0L;
            flow.inActiveList = true;
            activeList.addLast(flow);
        }
    }

    /**
     * Polls the next task payload according to DRR scheduling.
     */
    public synchronized Optional<T> poll() {
        return pollTask().map(DrrTask::payload);
    }

    /**
     * Polls the next {@link DrrTask} (including flow ID and cost) according to DRR scheduling.
     */
    public synchronized Optional<DrrTask<T>> pollTask() {
        while (currentFlow != null || !activeList.isEmpty()) {
            if (currentFlow == null) {
                FlowState<T> next = activeList.pollFirst();
                if (next == null) {
                    return Optional.empty();
                }
                if (next.removed || next.queue.isEmpty()) {
                    next.inActiveList = false;
                    next.deficitCounter = 0L;
                    continue;
                }
                next.inActiveList = false;
                next.deficitCounter = saturatingAdd(next.deficitCounter, next.quantum);
                currentFlow = next;
            }

            DrrTask<T> head = currentFlow.queue.peekFirst();
            if (head == null || currentFlow.removed) {
                currentFlow.deficitCounter = 0L;
                currentFlow = null;
                continue;
            }

            if (head.cost() <= currentFlow.deficitCounter) {
                currentFlow.queue.pollFirst();
                currentFlow.deficitCounter -= head.cost();
                totalPending--;
                totalDispatched++;
                totalCostDispatched += head.cost();

                if (currentFlow.queue.isEmpty()) {
                    currentFlow.deficitCounter = 0L;
                    currentFlow = null;
                }
                return Optional.of(head);
            }

            // Cannot afford head task in this round
            if (activeList.isEmpty()) {
                // Only one active flow remains: fast-forward solo rounds in O(1)
                long needed = head.cost() - currentFlow.deficitCounter;
                long extraRounds = (needed + currentFlow.quantum - 1L) / currentFlow.quantum;
                long added = safeMultiply(extraRounds, currentFlow.quantum);
                currentFlow.deficitCounter = saturatingAdd(currentFlow.deficitCounter, added);
            } else {
                // Retain unused deficit and rotate to back of active list
                currentFlow.inActiveList = true;
                activeList.addLast(currentFlow);
                currentFlow = null;
            }
        }
        return Optional.empty();
    }

    public synchronized long deficitOf(String flowId) {
        FlowState<T> flow = requireFlow(flowId);
        return flow.deficitCounter;
    }

    public synchronized int pendingCount() {
        return totalPending;
    }

    public synchronized int pendingCount(String flowId) {
        FlowState<T> flow = flows.get(flowId);
        return flow == null ? 0 : flow.queue.size();
    }

    public synchronized DrrSnapshot snapshot() {
        int active = 0;
        for (FlowState<T> flow : flows.values()) {
            if (!flow.queue.isEmpty()) {
                active++;
            }
        }
        return new DrrSnapshot(
                flows.size(),
                active,
                totalPending,
                totalEnqueued,
                totalDispatched,
                totalCostDispatched
        );
    }

    private FlowState<T> requireFlow(String flowId) {
        FlowState<T> flow = flows.get(flowId);
        if (flow == null) {
            throw new IllegalArgumentException("Unknown flow: " + flowId);
        }
        return flow;
    }

    private static long saturatingAdd(long a, long b) {
        return (Long.MAX_VALUE - a < b) ? Long.MAX_VALUE : (a + b);
    }

    private static long safeMultiply(long a, long b) {
        if (a > 0 && b > Long.MAX_VALUE / a) {
            return Long.MAX_VALUE;
        }
        return a * b;
    }

    private static void validateFlowId(String flowId) {
        if (flowId == null || flowId.isBlank()) {
            throw new IllegalArgumentException("flowId must not be null or blank");
        }
    }

    private static void validatePositive(long value, String name) {
        if (value <= 0L) {
            throw new IllegalArgumentException(name + " must be > 0, got: " + value);
        }
    }
}
