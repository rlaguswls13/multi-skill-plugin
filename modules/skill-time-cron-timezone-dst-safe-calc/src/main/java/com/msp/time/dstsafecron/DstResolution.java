package com.msp.time.dstsafecron;

import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.util.List;
import java.util.Objects;

/**
 * Result of resolving a requested wall-clock {@link LocalDateTime} in a {@link ZoneId}
 * according to explicit DST gap and overlap policies.
 */
public record DstResolution(
        LocalDateTime requestedLocalTime,
        ZoneId zoneId,
        DstEventKind eventKind,
        List<ZonedDateTime> resolvedExecutions,
        boolean skipped
) {

    public DstResolution {
        Objects.requireNonNull(requestedLocalTime, "requestedLocalTime must not be null");
        Objects.requireNonNull(zoneId, "zoneId must not be null");
        Objects.requireNonNull(eventKind, "eventKind must not be null");
        Objects.requireNonNull(resolvedExecutions, "resolvedExecutions must not be null");
        resolvedExecutions = List.copyOf(resolvedExecutions);
    }
}
