package com.msp.msg.webhookq;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * In-memory webhook delivery scheduler with exponential backoff retry and automatic endpoint
 * circuit-disabling after consecutive delivery failures.
 */
public final class WebhookDeliveryQueue {

    public enum Status { PENDING, DELIVERED, DEAD_LETTERED, ENDPOINT_DISABLED }

    public record DeliveryTask(
            String taskId,
            String endpointUrl,
            String payload,
            int attempts,
            Instant nextAttemptAt,
            Status status) {}

    private final Clock clock;
    private final int maxAttempts;
    private final Duration initialBackoff;
    private final int consecutiveFailuresToDisable;
    private final List<DeliveryTask> queue = new ArrayList<>();
    private final Map<String, Integer> endpointFailures = new HashMap<>();

    public WebhookDeliveryQueue(Clock clock, int maxAttempts, Duration initialBackoff, int consecutiveFailuresToDisable) {
        this.clock = Objects.requireNonNull(clock, "clock cannot be null");
        if (maxAttempts <= 0 || consecutiveFailuresToDisable <= 0) {
            throw new IllegalArgumentException("maxAttempts and consecutiveFailuresToDisable must be positive");
        }
        this.maxAttempts = maxAttempts;
        this.initialBackoff = Objects.requireNonNull(initialBackoff, "initialBackoff cannot be null");
        this.consecutiveFailuresToDisable = consecutiveFailuresToDisable;
    }

    public synchronized DeliveryTask enqueue(String taskId, String endpointUrl, String payload) {
        Objects.requireNonNull(taskId, "taskId cannot be null");
        Objects.requireNonNull(endpointUrl, "endpointUrl cannot be null");
        if (isEndpointDisabled(endpointUrl)) {
            return new DeliveryTask(taskId, endpointUrl, payload, 0, clock.instant(), Status.ENDPOINT_DISABLED);
        }
        DeliveryTask task = new DeliveryTask(taskId, endpointUrl, payload, 0, clock.instant(), Status.PENDING);
        queue.add(task);
        return task;
    }

    public synchronized List<DeliveryTask> pollDue(int maxBatch) {
        Instant now = clock.instant();
        List<DeliveryTask> due = new ArrayList<>();
        Iterator<DeliveryTask> it = queue.iterator();
        while (it.hasNext() && due.size() < maxBatch) {
            DeliveryTask t = it.next();
            if (isEndpointDisabled(t.endpointUrl())) {
                it.remove();
                continue;
            }
            if (!t.nextAttemptAt().isAfter(now)) {
                due.add(t);
                it.remove();
            }
        }
        return List.copyOf(due);
    }

    public synchronized DeliveryTask markSuccess(DeliveryTask task) {
        endpointFailures.put(task.endpointUrl(), 0);
        return new DeliveryTask(task.taskId(), task.endpointUrl(), task.payload(),
                task.attempts() + 1, clock.instant(), Status.DELIVERED);
    }

    public synchronized DeliveryTask markFailure(DeliveryTask task) {
        int nextAttempts = task.attempts() + 1;
        int epFails = endpointFailures.merge(task.endpointUrl(), 1, Integer::sum);
        if (epFails >= consecutiveFailuresToDisable) {
            return new DeliveryTask(task.taskId(), task.endpointUrl(), task.payload(),
                    nextAttempts, clock.instant(), Status.ENDPOINT_DISABLED);
        }
        if (nextAttempts >= maxAttempts) {
            return new DeliveryTask(task.taskId(), task.endpointUrl(), task.payload(),
                    nextAttempts, clock.instant(), Status.DEAD_LETTERED);
        }
        long mult = 1L << Math.min(10, nextAttempts - 1);
        Instant nextAt = clock.instant().plus(initialBackoff.multipliedBy(mult));
        DeliveryTask retry = new DeliveryTask(task.taskId(), task.endpointUrl(), task.payload(),
                nextAttempts, nextAt, Status.PENDING);
        queue.add(retry);
        return retry;
    }

    public synchronized boolean isEndpointDisabled(String endpointUrl) {
        return endpointFailures.getOrDefault(endpointUrl, 0) >= consecutiveFailuresToDisable;
    }

    public synchronized void reEnableEndpoint(String endpointUrl) {
        endpointFailures.remove(endpointUrl);
    }
}
