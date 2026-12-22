package com.msp.val.cronguard;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/**
 * Safety policy guard for 5-field (Unix) and 6-field (Spring/Quartz with seconds) cron expressions,
 * blocking overly frequent schedules such as every-second or sub-threshold interval jobs.
 */
public final class CronPolicySafetyGuard {

    public record PolicyResult(boolean allowed, int estimatedMinIntervalSeconds, List<String> violations) {}

    private CronPolicySafetyGuard() {}

    public static PolicyResult evaluate(String cronExpression, int minAllowedIntervalSeconds, boolean allowSecondsField) {
        Objects.requireNonNull(cronExpression, "cronExpression cannot be null");
        if (minAllowedIntervalSeconds <= 0) {
            throw new IllegalArgumentException("minAllowedIntervalSeconds must be positive");
        }
        String[] fields = cronExpression.trim().split("\\s+");
        if (fields.length != 5 && fields.length != 6) {
            return new PolicyResult(false, 0, List.of("Cron expression must have 5 or 6 fields"));
        }
        List<String> violations = new ArrayList<>();
        int estimatedIntervalSec;
        if (fields.length == 6) {
            if (!allowSecondsField) {
                violations.add("6-field second-level cron expressions are disallowed by policy");
            }
            estimatedIntervalSec = estimateSecondsInterval(fields[0], fields[1]);
        } else {
            estimatedIntervalSec = estimateMinutesInterval(fields[0]) * 60;
        }
        if (estimatedIntervalSec < minAllowedIntervalSeconds) {
            violations.add("Estimated interval " + estimatedIntervalSec + "s is below minimum policy " + minAllowedIntervalSeconds + "s");
        }
        return new PolicyResult(violations.isEmpty(), estimatedIntervalSec, List.copyOf(violations));
    }

    private static int estimateSecondsInterval(String secField, String minField) {
        if ("*".equals(secField)) return 1;
        if (secField.startsWith("*/")) {
            return Math.max(1, Integer.parseInt(secField.substring(2)));
        }
        if (secField.contains(",") || secField.contains("-")) {
            return 1;
        }
        return estimateMinutesInterval(minField) * 60;
    }

    private static int estimateMinutesInterval(String minField) {
        if ("*".equals(minField)) return 1;
        if (minField.startsWith("*/")) {
            return Math.max(1, Integer.parseInt(minField.substring(2)));
        }
        if (minField.contains(",")) {
            String[] parts = minField.split(",");
            int minGap = 60;
            for (int i = 1; i < parts.length; i++) {
                int gap = Math.abs(Integer.parseInt(parts[i].trim()) - Integer.parseInt(parts[i - 1].trim()));
                if (gap > 0 && gap < minGap) minGap = gap;
            }
            return minGap;
        }
        if (minField.contains("-")) return 1;
        return 60;
    }
}
