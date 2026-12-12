package com.msp.time.awsschedule;

import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;

class AwsScheduleExpressionTest {

    private static final ZoneId UTC = ZoneId.of("UTC");

    @Test
    void rateExpressionsNextNExecutions() {
        AwsScheduleExpression rate5m = AwsScheduleExpression.parse("rate(5 minutes)");
        assertEquals(AwsScheduleType.RATE, rate5m.type());
        assertEquals(Optional.of(Duration.ofMinutes(5)), rate5m.rateDuration());

        ZonedDateTime start = ZonedDateTime.of(2026, 6, 1, 12, 0, 0, 0, UTC);
        List<ZonedDateTime> next3 = rate5m.nextExecutions(start, 3);
        assertEquals(List.of(
                ZonedDateTime.of(2026, 6, 1, 12, 5, 0, 0, UTC),
                ZonedDateTime.of(2026, 6, 1, 12, 10, 0, 0, UTC),
                ZonedDateTime.of(2026, 6, 1, 12, 15, 0, 0, UTC)
        ), next3);

        AwsScheduleExpression rate1h = AwsScheduleExpression.parse("rate(1 hour)");
        assertEquals(ZonedDateTime.of(2026, 6, 1, 13, 0, 0, 0, UTC), rate1h.nextExecution(start).orElseThrow());

        AwsScheduleExpression rate2d = AwsScheduleExpression.parse("rate(2 days)");
        assertEquals(ZonedDateTime.of(2026, 6, 3, 12, 0, 0, 0, UTC), rate2d.nextExecution(start).orElseThrow());
    }

    @Test
    void rateEnforcesAwsSingularAndPluralUnitRules() {
        assertTrue(AwsScheduleExpression.isValid("rate(1 minute)"));
        assertTrue(AwsScheduleExpression.isValid("rate(1 hour)"));
        assertTrue(AwsScheduleExpression.isValid("rate(1 day)"));
        assertTrue(AwsScheduleExpression.isValid("rate(5 minutes)"));

        ValidationResult badSingular = AwsScheduleExpression.validate("rate(1 minutes)");
        assertFalse(badSingular.valid());
        assertNotNull(badSingular.errorMessage());

        ValidationResult badPlural = AwsScheduleExpression.validate("rate(5 minute)");
        assertFalse(badPlural.valid());

        assertFalse(AwsScheduleExpression.isValid("rate(0 minutes)"));
        assertFalse(AwsScheduleExpression.isValid("rate(-2 hours)"));
        assertFalse(AwsScheduleExpression.isValid("rate(10 seconds)")); // AWS EventBridge does not support seconds
    }

    @Test
    void awsCronDailyAndWeekdaySchedules() {
        AwsScheduleExpression noonDaily = AwsScheduleExpression.parse("cron(0 12 * * ? *)");
        assertEquals(AwsScheduleType.CRON, noonDaily.type());
        assertEquals(Optional.empty(), noonDaily.rateDuration());

        ZonedDateTime morning = ZonedDateTime.of(2026, 6, 1, 9, 30, 0, 0, UTC);
        assertEquals(ZonedDateTime.of(2026, 6, 1, 12, 0, 0, 0, UTC), noonDaily.nextExecution(morning).orElseThrow());

        AwsScheduleExpression weekdays = AwsScheduleExpression.parse("cron(15 10 ? * MON-FRI *)");
        // 2026-06-05 is Friday 10:15 -> next is Monday 2026-06-08 10:15
        ZonedDateTime fri = ZonedDateTime.of(2026, 6, 5, 10, 15, 0, 0, UTC);
        assertEquals(ZonedDateTime.of(2026, 6, 8, 10, 15, 0, 0, UTC), weekdays.nextExecution(fri).orElseThrow());
    }

    @Test
    void awsCronSpecialsL_W_Hash() {
        // Last Friday of June 2026 = June 26
        AwsScheduleExpression lastFri = AwsScheduleExpression.parse("cron(0 18 ? * 6L *)");
        assertEquals(
                ZonedDateTime.of(2026, 6, 26, 18, 0, 0, 0, UTC),
                lastFri.nextExecution(ZonedDateTime.of(2026, 6, 1, 0, 0, 0, 0, UTC)).orElseThrow()
        );

        // 3rd Friday of June 2026 = June 19
        AwsScheduleExpression thirdFri = AwsScheduleExpression.parse("cron(30 9 ? * FRI#3 *)");
        assertEquals(
                ZonedDateTime.of(2026, 6, 19, 9, 30, 0, 0, UTC),
                thirdFri.nextExecution(ZonedDateTime.of(2026, 6, 1, 0, 0, 0, 0, UTC)).orElseThrow()
        );

        // 1W in Aug 2026 (Aug 1 is Saturday -> Mon Aug 3)
        AwsScheduleExpression firstW = AwsScheduleExpression.parse("cron(0 8 1W * ? 2026)");
        assertEquals(
                ZonedDateTime.of(2026, 8, 3, 8, 0, 0, 0, UTC),
                firstW.nextExecution(ZonedDateTime.of(2026, 8, 1, 0, 0, 0, 0, UTC)).orElseThrow()
        );
    }

    @Test
    void awsCronYearExhaustionReturnsEmpty() {
        AwsScheduleExpression expired = AwsScheduleExpression.parse("cron(0 0 1 1 ? 2025)");
        assertEquals(Optional.empty(), expired.nextExecution(ZonedDateTime.of(2026, 1, 1, 0, 0, 0, 0, UTC)));
        assertTrue(expired.nextExecutions(ZonedDateTime.of(2026, 1, 1, 0, 0, 0, 0, UTC), 5).isEmpty());
    }

    @Test
    void invalidAwsExpressionsRejectedWithReason() {
        assertFalse(AwsScheduleExpression.isValid(null));
        assertFalse(AwsScheduleExpression.isValid(""));
        assertFalse(AwsScheduleExpression.isValid("0 12 * * ? *")); // missing cron(...)
        assertFalse(AwsScheduleExpression.isValid("cron(0 12 * * ?)")); // only 5 fields
        assertFalse(AwsScheduleExpression.isValid("cron(0 12 ? * ? *)")); // both ?
        assertFalse(AwsScheduleExpression.isValid("cron(0 12 * * * *)")); // neither ?
        assertThrows(IllegalArgumentException.class, () -> AwsScheduleExpression.parse("every(5 minutes)"));
    }
}
