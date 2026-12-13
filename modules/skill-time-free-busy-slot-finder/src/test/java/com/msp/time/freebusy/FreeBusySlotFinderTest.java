package com.msp.time.freebusy;

import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class FreeBusySlotFinderTest {

    @Test
    void findsCommonAvailableWindowsAcrossMultipleAttendees() {
        Instant dayStart = Instant.parse("2026-06-01T09:00:00Z");
        Instant dayEnd = Instant.parse("2026-06-01T17:00:00Z");

        AttendeeCalendar alice = AttendeeCalendar.of("alice", List.of(
                TimeSlot.of(Instant.parse("2026-06-01T09:00:00Z"), Instant.parse("2026-06-01T10:30:00Z")),
                TimeSlot.of(Instant.parse("2026-06-01T13:00:00Z"), Instant.parse("2026-06-01T14:00:00Z"))
        ));
        AttendeeCalendar bob = AttendeeCalendar.of("bob", List.of(
                TimeSlot.of(Instant.parse("2026-06-01T10:00:00Z"), Instant.parse("2026-06-01T11:30:00Z")),
                TimeSlot.of(Instant.parse("2026-06-01T15:00:00Z"), Instant.parse("2026-06-01T17:00:00Z"))
        ));

        SlotSearchRequest req = SlotSearchRequest.builder()
                .window(dayStart, dayEnd)
                .meetingDuration(Duration.ofMinutes(60))
                .addAttendee(alice)
                .addAttendee(bob)
                .build();

        List<TimeSlot> windows = FreeBusySlotFinder.findAvailableWindows(req);
        assertEquals(List.of(
                TimeSlot.of(Instant.parse("2026-06-01T11:30:00Z"), Instant.parse("2026-06-01T13:00:00Z")),
                TimeSlot.of(Instant.parse("2026-06-01T14:00:00Z"), Instant.parse("2026-06-01T15:00:00Z"))
        ), windows);
    }

    @Test
    void respectsCrossTimezoneWorkingWindows() {
        // Mon 2026-06-01
        // Seoul (UTC+9) 09:00-18:00 -> 00:00-09:00 UTC
        // London (UTC+1 BST in June) 09:00-17:00 -> 08:00-16:00 UTC
        // Overlap = 08:00-09:00 UTC (1 hour)
        AttendeeCalendar seoulDev = AttendeeCalendar.of("seoul", List.of(),
                WorkingWindow.weekdaysNineToSix(ZoneId.of("Asia/Seoul")));
        AttendeeCalendar londonPm = AttendeeCalendar.of("london", List.of(),
                WorkingWindow.weekdaysNineToFive(ZoneId.of("Europe/London")));

        SlotSearchRequest req = SlotSearchRequest.builder()
                .window(Instant.parse("2026-06-01T00:00:00Z"), Instant.parse("2026-06-01T23:59:59Z"))
                .meetingDuration(Duration.ofMinutes(45))
                .addAttendee(seoulDev)
                .addAttendee(londonPm)
                .build();

        List<TimeSlot> windows = FreeBusySlotFinder.findAvailableWindows(req);
        assertEquals(List.of(
                TimeSlot.of(Instant.parse("2026-06-01T08:00:00Z"), Instant.parse("2026-06-01T09:00:00Z"))
        ), windows);
    }

    @Test
    void appliesBeforeAndAfterBuffersAroundBusySlots() {
        AttendeeCalendar alice = AttendeeCalendar.of("alice", List.of(
                TimeSlot.of(Instant.parse("2026-06-01T10:00:00Z"), Instant.parse("2026-06-01T11:00:00Z"))
        ));

        SlotSearchRequest req = SlotSearchRequest.builder()
                .window(Instant.parse("2026-06-01T09:00:00Z"), Instant.parse("2026-06-01T12:00:00Z"))
                .meetingDuration(Duration.ofMinutes(30))
                .bufferBefore(Duration.ofMinutes(15)) // 15m clear after busy ends -> 11:15
                .bufferAfter(Duration.ofMinutes(10))  // 10m clear before busy starts -> 09:50
                .addAttendee(alice)
                .build();

        List<TimeSlot> windows = FreeBusySlotFinder.findAvailableWindows(req);
        assertEquals(List.of(
                TimeSlot.of(Instant.parse("2026-06-01T09:00:00Z"), Instant.parse("2026-06-01T09:50:00Z")),
                TimeSlot.of(Instant.parse("2026-06-01T11:15:00Z"), Instant.parse("2026-06-01T12:00:00Z"))
        ), windows);
    }

    @Test
    void generatesSteppedCandidateSlots() {
        SlotSearchRequest req = SlotSearchRequest.builder()
                .window(Instant.parse("2026-06-01T10:00:00Z"), Instant.parse("2026-06-01T11:00:00Z"))
                .meetingDuration(Duration.ofMinutes(30))
                .slotStep(Duration.ofMinutes(15))
                .build();

        List<TimeSlot> candidates = FreeBusySlotFinder.findCandidateSlots(req);
        assertEquals(List.of(
                TimeSlot.of(Instant.parse("2026-06-01T10:00:00Z"), Instant.parse("2026-06-01T10:30:00Z")),
                TimeSlot.of(Instant.parse("2026-06-01T10:15:00Z"), Instant.parse("2026-06-01T10:45:00Z")),
                TimeSlot.of(Instant.parse("2026-06-01T10:30:00Z"), Instant.parse("2026-06-01T11:00:00Z"))
        ), candidates);
    }

    @Test
    void rejectsInvalidRequestsAndTimeSlots() {
        Instant t1 = Instant.parse("2026-06-01T10:00:00Z");
        Instant t2 = Instant.parse("2026-06-01T09:00:00Z");
        assertThrows(IllegalArgumentException.class, () -> TimeSlot.of(t1, t2));
        assertThrows(IllegalArgumentException.class, () -> SlotSearchRequest.builder()
                .window(t2, t1)
                .meetingDuration(Duration.ZERO)
                .build());
    }
}
