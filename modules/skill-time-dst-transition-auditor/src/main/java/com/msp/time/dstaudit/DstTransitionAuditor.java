package com.msp.time.dstaudit;

import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.time.zone.ZoneOffsetTransition;
import java.time.zone.ZoneRules;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/**
 * Audits and lists all Daylight Saving Time (DST) transitions for a given ZoneId and calendar year.
 */
public final class DstTransitionAuditor {

    public enum TransitionKind { SPRING_FORWARD_GAP, FALL_BACK_OVERLAP }

    public record TransitionEvent(
            Instant instant,
            ZoneOffset offsetBefore,
            ZoneOffset offsetAfter,
            Duration offsetDelta,
            TransitionKind kind
    ) {
    }

    private DstTransitionAuditor() {
    }

    public static List<TransitionEvent> auditYear(ZoneId zoneId, int year) {
        Objects.requireNonNull(zoneId, "zoneId must not be null");
        ZoneRules rules = zoneId.getRules();
        Instant start = LocalDate.of(year, 1, 1).atStartOfDay(zoneId).toInstant().minusSeconds(1);
        Instant end = LocalDate.of(year + 1, 1, 1).atStartOfDay(zoneId).toInstant();

        List<TransitionEvent> events = new ArrayList<>();
        ZoneOffsetTransition next = rules.nextTransition(start);
        while (next != null && next.getInstant().isBefore(end)) {
            events.add(new TransitionEvent(
                    next.getInstant(),
                    next.getOffsetBefore(),
                    next.getOffsetAfter(),
                    next.getDuration(),
                    next.isGap() ? TransitionKind.SPRING_FORWARD_GAP : TransitionKind.FALL_BACK_OVERLAP
            ));
            next = rules.nextTransition(next.getInstant());
        }
        return List.copyOf(events);
    }

    public static boolean observesDst(ZoneId zoneId, int year) {
        return !auditYear(zoneId, year).isEmpty();
    }
}
