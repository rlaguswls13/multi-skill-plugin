package com.msp.time.freebusy;

import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;

/**
 * Finds mutually available meeting windows and candidate slots across multiple attendees'
 * busy calendars and local working-hour windows.
 */
public final class FreeBusySlotFinder {

    private FreeBusySlotFinder() {
    }

    /**
     * Merges overlapping and adjacent {@link TimeSlot} intervals in {@code O(N log N)}.
     */
    public static List<TimeSlot> mergeIntervals(Collection<TimeSlot> slots) {
        Objects.requireNonNull(slots, "slots must not be null");
        List<TimeSlot> nonEmpty = new ArrayList<>();
        for (TimeSlot s : slots) {
            if (s != null && !s.isEmpty()) {
                nonEmpty.add(s);
            }
        }
        if (nonEmpty.isEmpty()) {
            return List.of();
        }
        nonEmpty.sort(Comparator.comparing(TimeSlot::start).thenComparing(TimeSlot::end));

        List<TimeSlot> merged = new ArrayList<>();
        Instant curStart = nonEmpty.get(0).start();
        Instant curEnd = nonEmpty.get(0).end();
        for (int i = 1; i < nonEmpty.size(); i++) {
            TimeSlot next = nonEmpty.get(i);
            if (!next.start().isAfter(curEnd)) {
                if (next.end().isAfter(curEnd)) {
                    curEnd = next.end();
                }
            } else {
                merged.add(new TimeSlot(curStart, curEnd));
                curStart = next.start();
                curEnd = next.end();
            }
        }
        merged.add(new TimeSlot(curStart, curEnd));
        return List.copyOf(merged);
    }

    /**
     * Computes the intersection of two interval lists in {@code O(N + M)} after normalization.
     */
    public static List<TimeSlot> intersectIntervals(List<TimeSlot> first, List<TimeSlot> second) {
        List<TimeSlot> a = mergeIntervals(first);
        List<TimeSlot> b = mergeIntervals(second);
        List<TimeSlot> out = new ArrayList<>();
        int i = 0;
        int j = 0;
        while (i < a.size() && j < b.size()) {
            Instant start = a.get(i).start().isAfter(b.get(j).start()) ? a.get(i).start() : b.get(j).start();
            Instant end = a.get(i).end().isBefore(b.get(j).end()) ? a.get(i).end() : b.get(j).end();
            if (end.isAfter(start)) {
                out.add(new TimeSlot(start, end));
            }
            if (a.get(i).end().isBefore(b.get(j).end())) {
                i++;
            } else {
                j++;
            }
        }
        return List.copyOf(out);
    }

    /**
     * Subtracts {@code busy} intervals from {@code available} intervals.
     */
    public static List<TimeSlot> subtractIntervals(List<TimeSlot> available, List<TimeSlot> busy) {
        List<TimeSlot> avail = mergeIntervals(available);
        List<TimeSlot> blocked = mergeIntervals(busy);
        if (avail.isEmpty() || blocked.isEmpty()) {
            return avail;
        }
        List<TimeSlot> result = new ArrayList<>();
        int bIdx = 0;
        for (TimeSlot window : avail) {
            Instant cur = window.start();
            while (bIdx < blocked.size() && !blocked.get(bIdx).end().isAfter(window.start())) {
                bIdx++;
            }
            int k = bIdx;
            while (k < blocked.size() && blocked.get(k).start().isBefore(window.end())) {
                TimeSlot b = blocked.get(k);
                if (b.start().isAfter(cur)) {
                    result.add(new TimeSlot(cur, b.start()));
                }
                if (b.end().isAfter(cur)) {
                    cur = b.end();
                }
                if (!cur.isBefore(window.end())) {
                    break;
                }
                k++;
            }
            if (cur.isBefore(window.end())) {
                result.add(new TimeSlot(cur, window.end()));
            }
        }
        return List.copyOf(result);
    }

    /**
     * Finds all maximal mutually free windows of length {@code >= meetingDuration}.
     * Buffers expand existing busy intervals (so meetings keep {@code bufferBefore} clear before
     * starting and {@code bufferAfter} clear after ending relative to existing busy blocks).
     */
    public static List<TimeSlot> findAvailableWindows(SlotSearchRequest request) {
        Objects.requireNonNull(request, "request must not be null");
        List<TimeSlot> commonAvailable = List.of(new TimeSlot(request.windowStart(), request.windowEnd()));

        List<TimeSlot> allBusy = new ArrayList<>();
        for (AttendeeCalendar attendee : request.attendees()) {
            if (attendee.workingWindow() != null) {
                List<TimeSlot> workSlots = attendee.workingWindow()
                        .toSlotsWithin(request.windowStart(), request.windowEnd());
                commonAvailable = intersectIntervals(commonAvailable, workSlots);
                if (commonAvailable.isEmpty()) {
                    return List.of();
                }
            }
            for (TimeSlot busy : attendee.busySlots()) {
                if (busy == null || busy.isEmpty()) {
                    continue;
                }
                // A meeting cannot end within bufferAfter before a busy block, nor start within bufferBefore after a busy block.
                Instant expandedStart = busy.start().minus(request.bufferAfter());
                Instant expandedEnd = busy.end().plus(request.bufferBefore());
                allBusy.add(new TimeSlot(expandedStart, expandedEnd));
            }
        }

        List<TimeSlot> freeWindows = subtractIntervals(commonAvailable, allBusy);
        List<TimeSlot> qualifying = new ArrayList<>();
        for (TimeSlot free : freeWindows) {
            if (free.duration().compareTo(request.meetingDuration()) >= 0) {
                qualifying.add(free);
            }
        }
        return List.copyOf(qualifying);
    }

    /**
     * Generates concrete meeting slots of exact {@code meetingDuration} from available windows.
     * If {@code slotStep} is set, steps through each available window by {@code slotStep};
     * otherwise emits one earliest-aligned slot per available window.
     */
    public static List<TimeSlot> findCandidateSlots(SlotSearchRequest request) {
        List<TimeSlot> windows = findAvailableWindows(request);
        Duration duration = request.meetingDuration();
        Duration step = request.slotStep();

        List<TimeSlot> candidates = new ArrayList<>();
        for (TimeSlot window : windows) {
            if (step == null) {
                candidates.add(TimeSlot.of(window.start(), duration));
            } else {
                Instant cursor = window.start();
                while (!cursor.plus(duration).isAfter(window.end())) {
                    candidates.add(TimeSlot.of(cursor, duration));
                    cursor = cursor.plus(step);
                }
            }
        }
        return List.copyOf(candidates);
    }
}
