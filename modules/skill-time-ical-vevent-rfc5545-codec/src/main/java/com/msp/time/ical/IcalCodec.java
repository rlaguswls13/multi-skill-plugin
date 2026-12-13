package com.msp.time.ical;

import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.time.ZonedDateTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;

/**
 * Pure Java 21 RFC 5545 iCalendar (.ics) parser and builder supporting {@code VCALENDAR},
 * {@code VEVENT}, {@code VALARM}, UTF-8 octet-safe line folding/unfolding, and text escaping.
 */
public final class IcalCodec {

    private static final String CRLF = "\r\n";
    private static final int MAX_OCTETS_PER_LINE = 75;
    private static final DateTimeFormatter BASIC_DATE = DateTimeFormatter.ofPattern("yyyyMMdd", Locale.ROOT);
    private static final DateTimeFormatter BASIC_LOCAL_DATE_TIME = DateTimeFormatter.ofPattern("yyyyMMdd'T'HHmmss", Locale.ROOT);
    private static final DateTimeFormatter BASIC_UTC_DATE_TIME = DateTimeFormatter.ofPattern("yyyyMMdd'T'HHmmss'Z'", Locale.ROOT);

    private IcalCodec() {
    }

    /**
     * Parses an RFC 5545 iCalendar document into an {@link IcalCalendar}.
     */
    public static IcalCalendar parse(String icsContent) {
        Objects.requireNonNull(icsContent, "icsContent must not be null");
        List<String> lines = unfoldLines(icsContent);
        if (lines.isEmpty()) {
            throw new IllegalArgumentException("iCalendar content must not be empty");
        }

        boolean inCalendar = false;
        boolean sawCalendar = false;
        boolean inEvent = false;
        boolean inAlarm = false;

        String prodId = IcalCalendar.DEFAULT_PROD_ID;
        String version = IcalCalendar.DEFAULT_VERSION;
        String calScale = IcalCalendar.DEFAULT_CAL_SCALE;
        String method = null;
        List<IcalEvent> events = new ArrayList<>();

        IcalEvent.Builder eventBuilder = null;
        String alarmAction = null;
        String alarmTrigger = null;
        String alarmDescription = null;
        String alarmSummary = null;
        Integer alarmRepeat = null;
        String alarmDuration = null;

        for (String line : lines) {
            if (line.isBlank()) {
                continue;
            }
            ContentLine cl = parseContentLine(line);
            String name = cl.name();
            String value = cl.value();

            if ("BEGIN".equals(name)) {
                String comp = value.toUpperCase(Locale.ROOT);
                switch (comp) {
                    case "VCALENDAR" -> {
                        inCalendar = true;
                        sawCalendar = true;
                    }
                    case "VEVENT" -> {
                        if (!inCalendar) {
                            throw new IllegalArgumentException("VEVENT must appear inside VCALENDAR");
                        }
                        inEvent = true;
                        eventBuilder = IcalEvent.builder();
                    }
                    case "VALARM" -> {
                        if (!inEvent) {
                            throw new IllegalArgumentException("VALARM must appear inside VEVENT");
                        }
                        inAlarm = true;
                        alarmAction = null;
                        alarmTrigger = null;
                        alarmDescription = null;
                        alarmSummary = null;
                        alarmRepeat = null;
                        alarmDuration = null;
                    }
                    default -> {
                        // Ignore unsupported nested components gracefully
                    }
                }
                continue;
            }

            if ("END".equals(name)) {
                String comp = value.toUpperCase(Locale.ROOT);
                switch (comp) {
                    case "VALARM" -> {
                        if (!inAlarm) {
                            throw new IllegalArgumentException("Unexpected END:VALARM");
                        }
                        eventBuilder.addAlarm(new IcalAlarm(
                                alarmAction, alarmTrigger, alarmDescription, alarmSummary, alarmRepeat, alarmDuration));
                        inAlarm = false;
                    }
                    case "VEVENT" -> {
                        if (!inEvent) {
                            throw new IllegalArgumentException("Unexpected END:VEVENT");
                        }
                        events.add(eventBuilder.build());
                        eventBuilder = null;
                        inEvent = false;
                    }
                    case "VCALENDAR" -> {
                        if (!inCalendar) {
                            throw new IllegalArgumentException("Unexpected END:VCALENDAR");
                        }
                        inCalendar = false;
                    }
                    default -> {
                        // Ignore unsupported component close
                    }
                }
                continue;
            }

            if (inAlarm) {
                switch (name) {
                    case "ACTION" -> alarmAction = value;
                    case "TRIGGER" -> alarmTrigger = value;
                    case "DESCRIPTION" -> alarmDescription = unescapeText(value);
                    case "SUMMARY" -> alarmSummary = unescapeText(value);
                    case "REPEAT" -> alarmRepeat = Integer.parseInt(value.trim());
                    case "DURATION" -> alarmDuration = value.trim();
                    default -> {
                        // ignore extra alarm properties
                    }
                }
            } else if (inEvent) {
                switch (name) {
                    case "UID" -> eventBuilder.uid(unescapeText(value));
                    case "SUMMARY" -> eventBuilder.summary(unescapeText(value));
                    case "DESCRIPTION" -> eventBuilder.description(unescapeText(value));
                    case "LOCATION" -> eventBuilder.location(unescapeText(value));
                    case "DTSTART" -> {
                        ParsedDateTime dt = parseDateTimeValue(value, cl.params());
                        eventBuilder.dtStart(dt.dateTime());
                        if (dt.allDay()) {
                            eventBuilder.allDay(true);
                        }
                    }
                    case "DTEND" -> {
                        ParsedDateTime dt = parseDateTimeValue(value, cl.params());
                        eventBuilder.dtEnd(dt.dateTime());
                    }
                    case "DTSTAMP" -> eventBuilder.dtStamp(parseDateTimeValue(value, cl.params()).dateTime().toInstant());
                    case "RRULE" -> eventBuilder.rrule(value);
                    case "EXDATE" -> {
                        for (String token : value.split(",")) {
                            eventBuilder.addExDate(parseDateTimeValue(token.trim(), cl.params()).dateTime());
                        }
                    }
                    case "RDATE" -> {
                        for (String token : value.split(",")) {
                            eventBuilder.addRDate(parseDateTimeValue(token.trim(), cl.params()).dateTime());
                        }
                    }
                    case "STATUS" -> eventBuilder.status(value);
                    case "ORGANIZER" -> eventBuilder.organizer(value);
                    case "ATTENDEE" -> eventBuilder.addAttendee(value);
                    default -> eventBuilder.putExtraProperty(name, unescapeText(value));
                }
            } else if (inCalendar) {
                switch (name) {
                    case "PRODID" -> prodId = value;
                    case "VERSION" -> version = value;
                    case "CALSCALE" -> calScale = value;
                    case "METHOD" -> method = value;
                    default -> {
                        // ignore unknown calendar properties
                    }
                }
            }
        }

        if (!sawCalendar || inCalendar || inEvent || inAlarm) {
            throw new IllegalArgumentException("Malformed iCalendar structure: missing BEGIN/END VCALENDAR, VEVENT, or VALARM");
        }
        return new IcalCalendar(prodId, version, calScale, method, events);
    }

    /**
     * Serializes an {@link IcalCalendar} to RFC 5545 format with CRLF endings and 75-octet folding.
     */
    public static String write(IcalCalendar calendar) {
        Objects.requireNonNull(calendar, "calendar must not be null");
        StringBuilder sb = new StringBuilder();
        appendFolded(sb, "BEGIN:VCALENDAR");
        appendFolded(sb, "VERSION:" + calendar.version());
        appendFolded(sb, "PRODID:" + calendar.prodId());
        appendFolded(sb, "CALSCALE:" + calendar.calScale());
        if (calendar.method() != null && !calendar.method().isBlank()) {
            appendFolded(sb, "METHOD:" + calendar.method());
        }

        for (IcalEvent event : calendar.events()) {
            appendFolded(sb, "BEGIN:VEVENT");
            appendFolded(sb, "UID:" + escapeText(event.uid()));
            if (event.dtStamp() != null) {
                appendFolded(sb, "DTSTAMP:" + formatUtcInstant(event.dtStamp()));
            }
            appendFolded(sb, formatDateTimeProperty("DTSTART", event.dtStart(), event.allDay()));
            if (event.dtEnd() != null) {
                appendFolded(sb, formatDateTimeProperty("DTEND", event.dtEnd(), event.allDay()));
            }
            if (event.summary() != null) {
                appendFolded(sb, "SUMMARY:" + escapeText(event.summary()));
            }
            if (event.description() != null) {
                appendFolded(sb, "DESCRIPTION:" + escapeText(event.description()));
            }
            if (event.location() != null) {
                appendFolded(sb, "LOCATION:" + escapeText(event.location()));
            }
            if (event.status() != null) {
                appendFolded(sb, "STATUS:" + event.status());
            }
            if (event.rrule() != null && !event.rrule().isBlank()) {
                appendFolded(sb, "RRULE:" + event.rrule());
            }
            for (ZonedDateTime exDate : event.exDates()) {
                appendFolded(sb, formatDateTimeProperty("EXDATE", exDate, event.allDay()));
            }
            for (ZonedDateTime rDate : event.rDates()) {
                appendFolded(sb, formatDateTimeProperty("RDATE", rDate, event.allDay()));
            }
            if (event.organizer() != null) {
                appendFolded(sb, "ORGANIZER:" + event.organizer());
            }
            for (String attendee : event.attendees()) {
                appendFolded(sb, "ATTENDEE:" + attendee);
            }
            for (Map.Entry<String, String> extra : event.extraProperties().entrySet()) {
                appendFolded(sb, extra.getKey() + ":" + escapeText(extra.getValue()));
            }
            for (IcalAlarm alarm : event.alarms()) {
                appendFolded(sb, "BEGIN:VALARM");
                appendFolded(sb, "ACTION:" + alarm.action());
                appendFolded(sb, "TRIGGER:" + alarm.trigger());
                if (alarm.description() != null) {
                    appendFolded(sb, "DESCRIPTION:" + escapeText(alarm.description()));
                }
                if (alarm.summary() != null) {
                    appendFolded(sb, "SUMMARY:" + escapeText(alarm.summary()));
                }
                if (alarm.repeat() != null) {
                    appendFolded(sb, "REPEAT:" + alarm.repeat());
                }
                if (alarm.duration() != null) {
                    appendFolded(sb, "DURATION:" + alarm.duration());
                }
                appendFolded(sb, "END:VALARM");
            }
            appendFolded(sb, "END:VEVENT");
        }

        appendFolded(sb, "END:VCALENDAR");
        return sb.toString();
    }

    /**
     * Unfolds RFC 5545 folded lines (CRLF/LF followed by a single space or horizontal tab).
     */
    public static List<String> unfoldLines(String raw) {
        Objects.requireNonNull(raw, "raw must not be null");
        String normalized = raw.replace("\r\n", "\n").replace("\r", "\n");
        String[] physicalLines = normalized.split("\n", -1);
        List<String> unfolded = new ArrayList<>();
        for (String physical : physicalLines) {
            if (!physical.isEmpty() && (physical.charAt(0) == ' ' || physical.charAt(0) == '\t')) {
                if (unfolded.isEmpty()) {
                    throw new IllegalArgumentException("Continuation line without preceding content line");
                }
                int lastIdx = unfolded.size() - 1;
                unfolded.set(lastIdx, unfolded.get(lastIdx) + physical.substring(1));
            } else if (!physical.isEmpty()) {
                unfolded.add(physical);
            }
        }
        return unfolded;
    }

    /**
     * Folds a single content line so no physical line exceeds 75 UTF-8 octets,
     * never splitting inside a multi-byte UTF-8 code point.
     */
    public static String foldLine(String line) {
        Objects.requireNonNull(line, "line must not be null");
        if (line.getBytes(StandardCharsets.UTF_8).length <= MAX_OCTETS_PER_LINE) {
            return line;
        }
        StringBuilder out = new StringBuilder();
        int currentOctets = 0;
        int limit = MAX_OCTETS_PER_LINE;
        int i = 0;
        while (i < line.length()) {
            int cp = line.codePointAt(i);
            int charCount = Character.charCount(cp);
            int cpOctets = utf8OctetLength(cp);
            if (currentOctets + cpOctets > limit && currentOctets > 0) {
                out.append(CRLF).append(' ');
                currentOctets = 1; // leading space octet
                limit = MAX_OCTETS_PER_LINE;
            }
            out.appendCodePoint(cp);
            currentOctets += cpOctets;
            i += charCount;
        }
        return out.toString();
    }

    /**
     * Escapes text values per RFC 5545 Section 3.3.11.
     */
    public static String escapeText(String raw) {
        if (raw == null) {
            return null;
        }
        StringBuilder sb = new StringBuilder(raw.length() + 8);
        for (int i = 0; i < raw.length(); i++) {
            char c = raw.charAt(i);
            switch (c) {
                case '\\' -> sb.append("\\\\");
                case ';' -> sb.append("\\;");
                case ',' -> sb.append("\\,");
                case '\n' -> sb.append("\\n");
                case '\r' -> {
                    // normalize CRLF to \n by skipping CR before LF
                    if (i + 1 >= raw.length() || raw.charAt(i + 1) != '\n') {
                        sb.append("\\n");
                    }
                }
                default -> sb.append(c);
            }
        }
        return sb.toString();
    }

    /**
     * Unescapes RFC 5545 Section 3.3.11 escaped text.
     */
    public static String unescapeText(String escaped) {
        if (escaped == null) {
            return null;
        }
        StringBuilder sb = new StringBuilder(escaped.length());
        for (int i = 0; i < escaped.length(); i++) {
            char c = escaped.charAt(i);
            if (c == '\\' && i + 1 < escaped.length()) {
                char next = escaped.charAt(++i);
                switch (next) {
                    case 'n', 'N' -> sb.append('\n');
                    case '\\' -> sb.append('\\');
                    case ';' -> sb.append(';');
                    case ',' -> sb.append(',');
                    default -> {
                        sb.append('\\').append(next);
                    }
                }
            } else {
                sb.append(c);
            }
        }
        return sb.toString();
    }

    private static void appendFolded(StringBuilder sb, String line) {
        sb.append(foldLine(line)).append(CRLF);
    }

    private static String formatUtcInstant(Instant instant) {
        return BASIC_UTC_DATE_TIME.format(instant.atZone(ZoneOffset.UTC));
    }

    private static String formatDateTimeProperty(String propName, ZonedDateTime dt, boolean allDay) {
        if (allDay) {
            return propName + ";VALUE=DATE:" + BASIC_DATE.format(dt.toLocalDate());
        }
        ZoneId zone = dt.getZone();
        if (ZoneOffset.UTC.equals(zone) || "UTC".equals(zone.getId()) || "Z".equals(zone.getId())) {
            return propName + ":" + BASIC_UTC_DATE_TIME.format(dt.withZoneSameInstant(ZoneOffset.UTC));
        }
        return propName + ";TZID=" + zone.getId() + ":" + BASIC_LOCAL_DATE_TIME.format(dt.toLocalDateTime());
    }

    private static ParsedDateTime parseDateTimeValue(String value, Map<String, String> params) {
        String trimmed = value.trim();
        String valueParam = params.get("VALUE");
        String tzid = params.get("TZID");
        ZoneId zone = (tzid != null && !tzid.isBlank()) ? ZoneId.of(tzid) : ZoneOffset.UTC;

        try {
            if ("DATE".equalsIgnoreCase(valueParam) || (trimmed.length() == 8 && !trimmed.contains("T"))) {
                LocalDate date = LocalDate.parse(trimmed, BASIC_DATE);
                return new ParsedDateTime(ZonedDateTime.of(date, LocalTime.MIDNIGHT, zone), true);
            }
            if (trimmed.endsWith("Z")) {
                LocalDateTime ldt = LocalDateTime.parse(trimmed.substring(0, trimmed.length() - 1), BASIC_LOCAL_DATE_TIME);
                return new ParsedDateTime(ldt.atZone(ZoneOffset.UTC), false);
            }
            LocalDateTime ldt = LocalDateTime.parse(trimmed, BASIC_LOCAL_DATE_TIME);
            return new ParsedDateTime(ldt.atZone(zone), false);
        } catch (DateTimeParseException ex) {
            throw new IllegalArgumentException("Invalid RFC 5545 date-time value: " + value, ex);
        }
    }

    private static ContentLine parseContentLine(String line) {
        int colonIdx = indexOfUnquoted(line, ':');
        if (colonIdx <= 0) {
            throw new IllegalArgumentException("Invalid iCalendar content line (missing ':'): " + line);
        }
        String left = line.substring(0, colonIdx);
        String value = line.substring(colonIdx + 1);

        List<String> parts = splitUnquoted(left, ';');
        String name = parts.get(0).trim().toUpperCase(Locale.ROOT);
        Map<String, String> params = new LinkedHashMap<>();
        for (int i = 1; i < parts.size(); i++) {
            String p = parts.get(i);
            int eq = p.indexOf('=');
            if (eq > 0) {
                String pKey = p.substring(0, eq).trim().toUpperCase(Locale.ROOT);
                String pVal = stripQuotes(p.substring(eq + 1).trim());
                params.put(pKey, pVal);
            }
        }
        return new ContentLine(name, params, value);
    }

    private static int indexOfUnquoted(String s, char target) {
        boolean inQuotes = false;
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            if (c == '"') {
                inQuotes = !inQuotes;
            } else if (c == target && !inQuotes) {
                return i;
            }
        }
        return -1;
    }

    private static List<String> splitUnquoted(String s, char delim) {
        List<String> result = new ArrayList<>();
        boolean inQuotes = false;
        int start = 0;
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            if (c == '"') {
                inQuotes = !inQuotes;
            } else if (c == delim && !inQuotes) {
                result.add(s.substring(start, i));
                start = i + 1;
            }
        }
        result.add(s.substring(start));
        return result;
    }

    private static String stripQuotes(String s) {
        if (s.length() >= 2 && s.startsWith("\"") && s.endsWith("\"")) {
            return s.substring(1, s.length() - 1);
        }
        return s;
    }

    private static int utf8OctetLength(int codePoint) {
        if (codePoint <= 0x7F) return 1;
        if (codePoint <= 0x7FF) return 2;
        if (codePoint <= 0xFFFF) return 3;
        return 4;
    }

    private record ContentLine(String name, Map<String, String> params, String value) {
    }

    private record ParsedDateTime(ZonedDateTime dateTime, boolean allDay) {
    }
}
