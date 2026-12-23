package com.msp.time.apptremind;

import java.time.Duration;
import java.time.Instant;
import java.util.*;

/**
 * Pure Java 21 priority-queue appointment reminder scheduler supporting multi-offset lead reminders and cancellation.
 */
public final class AppointmentReminderQueue {

    public record Reminder(String appointmentId, Instant appointmentTime, Instant fireAt, Duration leadTime, String channel) {}

    private final PriorityQueue<Reminder> queue = new PriorityQueue<>(Comparator.comparing(Reminder::fireAt));
    private final Set<String> cancelled = new HashSet<>();

    public synchronized void schedule(String appointmentId, Instant appointmentTime, List<Duration> leadTimes, String channel) {
        if (appointmentId == null || appointmentTime == null || leadTimes == null) {
            throw new IllegalArgumentException("Invalid appointment reminder parameters");
        }
        cancelled.remove(appointmentId);
        for (Duration lead : leadTimes) {
            queue.add(new Reminder(appointmentId, appointmentTime, appointmentTime.minus(lead), lead, channel));
        }
    }

    public synchronized void cancel(String appointmentId) {
        cancelled.add(appointmentId);
    }

    public synchronized List<Reminder> pollDue(Instant now) {
        List<Reminder> due = new ArrayList<>();
        while (!queue.isEmpty() && !queue.peek().fireAt().isAfter(now)) {
            Reminder r = queue.poll();
            if (!cancelled.contains(r.appointmentId())) {
                due.add(r);
            }
        }
        return due;
    }

    public synchronized int pendingCount() {
        return queue.size();
    }
}
