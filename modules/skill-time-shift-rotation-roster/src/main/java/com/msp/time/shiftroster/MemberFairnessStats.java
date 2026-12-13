package com.msp.time.shiftroster;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;

/**
 * Fairness and workload balance summary for a single roster member.
 */
public record MemberFairnessStats(
        String memberId,
        int workingShifts,
        int offShifts,
        double totalHours,
        int nightOrOnCallShifts,
        Map<String, Integer> shiftCountsByCode
) {
    public MemberFairnessStats {
        Objects.requireNonNull(memberId, "memberId must not be null");
        shiftCountsByCode = Collections.unmodifiableMap(new LinkedHashMap<>(
                Objects.requireNonNull(shiftCountsByCode, "shiftCountsByCode must not be null")));
    }
}
