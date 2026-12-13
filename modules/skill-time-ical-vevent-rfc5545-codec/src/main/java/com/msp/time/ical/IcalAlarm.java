package com.msp.time.ical;

import java.util.Objects;

/**
 * Represents an RFC 5545 {@code VALARM} component attached to a {@code VEVENT}.
 */
public record IcalAlarm(
        String action,
        String trigger,
        String description,
        String summary,
        Integer repeat,
        String duration
) {
    public IcalAlarm {
        Objects.requireNonNull(action, "action must not be null");
        Objects.requireNonNull(trigger, "trigger must not be null");
        if (action.isBlank()) {
            throw new IllegalArgumentException("action must not be blank");
        }
        if (trigger.isBlank()) {
            throw new IllegalArgumentException("trigger must not be blank");
        }
        if (repeat != null && repeat < 0) {
            throw new IllegalArgumentException("repeat must be >= 0");
        }
    }

    public static IcalAlarm display(String trigger, String description) {
        return new IcalAlarm("DISPLAY", trigger, description, null, null, null);
    }

    public static IcalAlarm audio(String trigger) {
        return new IcalAlarm("AUDIO", trigger, null, null, null, null);
    }
}
