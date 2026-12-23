package com.msp.time.apptremind;

import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.time.Instant;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class AppointmentReminderQueueTest {

    @Test
    void firesRemindersInChronologicalOrder() {
        Instant appt = Instant.parse("2026-12-10T10:00:00Z");
        var q = new AppointmentReminderQueue();
        q.schedule("apt-1", appt, List.of(Duration.ofHours(24), Duration.ofHours(1), Duration.ofMinutes(15)), "PUSH");

        var first = q.pollDue(Instant.parse("2026-12-09T10:00:00Z"));
        assertEquals(1, first.size());
        assertEquals(Duration.ofHours(24), first.get(0).leadTime());

        var rest = q.pollDue(appt);
        assertEquals(2, rest.size());
        assertEquals(Duration.ofHours(1), rest.get(0).leadTime());
        assertEquals(Duration.ofMinutes(15), rest.get(1).leadTime());
    }

    @Test
    void skipsCancelledAppointments() {
        Instant appt = Instant.parse("2026-12-10T10:00:00Z");
        var q = new AppointmentReminderQueue();
        q.schedule("apt-2", appt, List.of(Duration.ofMinutes(30)), "SMS");
        q.cancel("apt-2");
        assertTrue(q.pollDue(appt).isEmpty());
    }

    @Test
    void rejectsNullParameters() {
        var q = new AppointmentReminderQueue();
        assertThrows(IllegalArgumentException.class, () -> q.schedule(null, Instant.now(), List.of(), "EMAIL"));
    }
}
