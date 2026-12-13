package com.msp.time.ical;

import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.time.ZonedDateTime;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class IcalCodecTest {

    @Test
    void roundTripVeventWithValarmAndRrule() {
        ZoneId seoul = ZoneId.of("Asia/Seoul");
        IcalEvent event = IcalEvent.builder()
                .uid("sprint-review-2026@msp.com")
                .dtStamp(Instant.parse("2026-06-01T00:00:00Z"))
                .dtStart(ZonedDateTime.of(2026, 6, 5, 14, 0, 0, 0, seoul))
                .dtEnd(ZonedDateTime.of(2026, 6, 5, 15, 0, 0, 0, seoul))
                .summary("Sprint Review, Q2; Team A\\B")
                .description("Agenda:\n1. Demo\n2. Retrospective")
                .location("Seoul HQ, Room 3; Floor 5")
                .rrule("FREQ=WEEKLY;INTERVAL=2;COUNT=6")
                .status("CONFIRMED")
                .addAlarm(IcalAlarm.display("-PT15M", "Meeting starts in 15 minutes"))
                .build();

        String ics = IcalCodec.write(IcalCalendar.ofEvent(event));
        assertTrue(ics.contains("BEGIN:VCALENDAR\r\n"));
        assertTrue(ics.contains("BEGIN:VEVENT\r\n"));
        assertTrue(ics.contains("BEGIN:VALARM\r\n"));
        assertTrue(ics.contains("DTSTART;TZID=Asia/Seoul:20260605T140000\r\n"));

        IcalCalendar parsed = IcalCodec.parse(ics);
        assertEquals(1, parsed.events().size());
        IcalEvent decoded = parsed.events().get(0);
        assertEquals(event, decoded);
    }

    @Test
    void lineFoldingAndUnfoldingPreservesUtf8MultibyteCharacters() {
        String longKorean = "SUMMARY:" + "정기배포회의_".repeat(15);
        String folded = IcalCodec.foldLine(longKorean);
        String[] physicalLines = folded.split("\r\n");
        assertTrue(physicalLines.length > 1);
        for (String line : physicalLines) {
            assertTrue(line.getBytes(StandardCharsets.UTF_8).length <= 75,
                    "Folded line exceeded 75 octets: " + line);
        }

        List<String> unfolded = IcalCodec.unfoldLines(folded);
        assertEquals(1, unfolded.size());
        assertEquals(longKorean, unfolded.get(0));
    }

    @Test
    void parsesAllDayEventsAndCommaSeparatedExDates() {
        String ics = """
                BEGIN:VCALENDAR
                VERSION:2.0
                PRODID:-//Test//Test//EN
                BEGIN:VEVENT
                UID:holiday-1
                DTSTART;VALUE=DATE:20260606
                DTEND;VALUE=DATE:20260607
                SUMMARY:Memorial Day
                EXDATE;VALUE=DATE:20270606,20280606
                END:VEVENT
                END:VCALENDAR
                """;
        IcalCalendar cal = IcalCodec.parse(ics);
        IcalEvent event = cal.events().get(0);
        assertTrue(event.allDay());
        assertEquals(ZonedDateTime.of(2026, 6, 6, 0, 0, 0, 0, ZoneOffset.UTC), event.dtStart());
        assertEquals(2, event.exDates().size());
    }

    @Test
    void escapeAndUnescapeTextRoundTrip() {
        String original = "Line1\nLine2; with, comma & backslash\\end";
        String escaped = IcalCodec.escapeText(original);
        assertEquals("Line1\\nLine2\\; with\\, comma & backslash\\\\end", escaped);
        assertEquals(original, IcalCodec.unescapeText(escaped));
    }

    @Test
    void rejectsMalformedCalendarAndInvalidDateTime() {
        assertThrows(IllegalArgumentException.class, () -> IcalCodec.parse(""));
        assertThrows(IllegalArgumentException.class, () -> IcalCodec.parse("BEGIN:VEVENT\r\nUID:1\r\nEND:VEVENT"));
        assertThrows(IllegalArgumentException.class, () -> IcalCodec.parse("""
                BEGIN:VCALENDAR
                BEGIN:VEVENT
                UID:bad-dt
                DTSTART:NOT_A_DATE
                END:VEVENT
                END:VCALENDAR
                """));
    }
}
