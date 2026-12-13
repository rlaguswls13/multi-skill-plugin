package com.msp.time.ical;

import java.util.List;
import java.util.Objects;

/**
 * Immutable representation of an RFC 5545 {@code VCALENDAR} container.
 */
public record IcalCalendar(
        String prodId,
        String version,
        String calScale,
        String method,
        List<IcalEvent> events
) {
    public static final String DEFAULT_PROD_ID = "-//MultiSkillPlugin//IcalCodec 2.0//EN";
    public static final String DEFAULT_VERSION = "2.0";
    public static final String DEFAULT_CAL_SCALE = "GREGORIAN";

    public IcalCalendar {
        prodId = (prodId == null || prodId.isBlank()) ? DEFAULT_PROD_ID : prodId;
        version = (version == null || version.isBlank()) ? DEFAULT_VERSION : version;
        calScale = (calScale == null || calScale.isBlank()) ? DEFAULT_CAL_SCALE : calScale;
        events = List.copyOf(Objects.requireNonNull(events, "events must not be null"));
    }

    public static IcalCalendar ofEvents(List<IcalEvent> events) {
        return new IcalCalendar(DEFAULT_PROD_ID, DEFAULT_VERSION, DEFAULT_CAL_SCALE, null, events);
    }

    public static IcalCalendar ofEvent(IcalEvent event) {
        Objects.requireNonNull(event, "event must not be null");
        return ofEvents(List.of(event));
    }
}
