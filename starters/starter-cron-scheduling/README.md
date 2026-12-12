# ⏱️ starter-cron-scheduling

> **Scheduling, Cron, Calendar, Timezone & SLA Starter Bundle — Working-Hours SLA Timer, Human Duration Parser/Formatter, Hybrid Logical Clock (HLC), Billing Cycle & Proration, and SLO Error Budget Burn Rate**

Zero-dependency Java 21 domain starter aggregating 10 single-purpose time, cron, calendar, timezone, distributed clock, billing, and SRE modules behind the unified `CronSchedulingKit` facade.

## Included Modules

### Batch 1 (SLA, Duration, HLC, Billing, SRE)
- `skill-time-working-hours-sla-timer` — Business-hours SLA elapsed duration, deadline, and breach evaluator excluding weekends, holidays, lunch breaks, and non-working hours
- `skill-time-duration-human-parser` — Human-readable duration parser & compact/verbose formatter (`2h30m`, `1d 4h 15s`, `500ms`, `3w2d`, `PT15M`)
- `skill-time-hybrid-logical-clock-hlc` — Distributed causal Hybrid Logical Clock (48-bit physical ms + 16-bit logical counter + nodeId) with total ordering and compact hex/ISO codec
- `skill-time-billing-cycle-proration` — Subscription billing anchor calculator (Jan 31 -> Feb 28/29 -> Mar 31 clamping) and exact `BigDecimal` daily proration
- `skill-time-sla-error-budget-burn-rate` — SLO availability error budget calculator, remaining budget tracker, Google SRE multi-window burn rate evaluator, and time-to-exhaustion estimator

### Batch 2 (Quartz Cron, AWS EventBridge, systemd OnCalendar, Conflict Detection, DST-Safe Calc)
- `skill-time-cron-quartz-7field-parser` — Quartz 6/7-field cron parser (`sec min hour dom month dow [year]`) supporting `?`, `L`, `L-n`, `LW`, `W`, `#`, and `nextExecution(ZonedDateTime)`
- `skill-time-cron-aws-rate-schedule` — AWS EventBridge `rate(...)` and 6-field `cron(...)` expression parser, strict singular/plural validator, and next-N execution calculator
- `skill-time-cron-systemd-calendar` — systemd `OnCalendar` expression parser (`daily`, `weekly`, `monthly`, `Mon..Fri 09:00:00`, `*-*-01 00:00:00`, `*:0/15`, optional timezone) and next execution calculator
- `skill-time-cron-conflict-window-finder` — Multi-job schedule collision/spike detector identifying time windows where `>= K` distinct jobs fire within a configurable overlap radius (`Duration`)
- `skill-time-cron-timezone-dst-safe-calc` — DST-safe zoned schedule calculator with explicit `GapPolicy` (`SHIFT_TO_TRANSITION_END`, `SHIFT_BY_GAP_DURATION`, `SKIP`) and `OverlapPolicy` (`PREFER_EARLIER_OFFSET`, `PREFER_LATER_OFFSET`, `FIRE_BOTH`)

## Gradle Dependency
```groovy
dependencies {
    implementation 'com.msp:starter-cron-scheduling:2.0.0'
}
```

### JitPack
```groovy
repositories {
    maven { url 'https://jitpack.io' }
}

dependencies {
    implementation 'com.github.rlaguswls13.multi-skill-plugin:starter-cron-scheduling:2.0.0'
}
```

## Quick Start (`CronSchedulingKit`)
```java
import com.msp.starter.cronsched.CronSchedulingKit;
import com.msp.time.billingcycle.BillingInterval;
import com.msp.time.billingcycle.BillingPeriod;
import com.msp.time.billingcycle.ProrationResult;
import com.msp.time.errorbudget.MultiWindowBurnRateAlert;
import com.msp.time.hlc.HlcTimestamp;
import com.msp.time.hlc.HybridLogicalClock;
import com.msp.time.slatimer.WorkingHoursSchedule;

import java.math.BigDecimal;
import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneId;
import java.time.ZonedDateTime;

// 1. Working-Hours SLA Timer (Mon-Fri 09:00-18:00, Lunch 12:00-13:00, Holidays)
WorkingHoursSchedule schedule = WorkingHoursSchedule.builder()
        .zoneId(ZoneId.of("Asia/Seoul"))
        .workHours(LocalTime.of(9, 0), LocalTime.of(18, 0))
        .lunchBreak(LocalTime.of(12, 0), LocalTime.of(13, 0))
        .addHoliday(LocalDate.of(2026, 6, 8))
        .build();
ZonedDateTime deadline = CronSchedulingKit.calculateSlaDeadline(
        schedule,
        ZonedDateTime.of(2026, 6, 5, 16, 0, 0, 0, ZoneId.of("Asia/Seoul")),
        CronSchedulingKit.parseDuration("4h30m"));

// 2. Human-Readable Duration Parse & Format
Duration parsed = CronSchedulingKit.parseDuration("1d 4h 15s");
String compact = CronSchedulingKit.formatDurationCompact(parsed); // "1d4h15s"
String verbose = CronSchedulingKit.formatDurationVerbose(parsed); // "1 day 4 hours 15 seconds"

// 3. Distributed Hybrid Logical Clock (HLC)
HybridLogicalClock hlc = CronSchedulingKit.createHlc("orders-node-1");
HlcTimestamp localTs = hlc.now();
String wireHex = CronSchedulingKit.encodeHlcHex(localTs);
HlcTimestamp merged = hlc.receive(CronSchedulingKit.decodeHlcHex(wireHex));

// 4. Subscription Billing Anchor & Exact BigDecimal Proration
LocalDate febRenewal = CronSchedulingKit.billingDateForCycle(
        LocalDate.of(2026, 1, 31), 1, BillingInterval.MONTHLY); // 2026-02-28
BillingPeriod april = CronSchedulingKit.billingPeriod(
        LocalDate.of(2026, 4, 1), 0, BillingInterval.MONTHLY);
ProrationResult upgrade = CronSchedulingKit.calculatePlanChange(
        new BigDecimal("49.00"), new BigDecimal("99.00"), april, LocalDate.of(2026, 4, 16), 2);

// 5. SLO Error Budget & Multi-Window Burn Rate (Google SRE)
Duration allowed = CronSchedulingKit.allowedDowntime(99.9, Duration.ofDays(30)); // 43m 12s
MultiWindowBurnRateAlert alert = CronSchedulingKit.evaluateFastBurn(
        99.9, Duration.ofDays(30), 0.02, 0.015); // CRITICAL firing (20x / 15x >= 14.4x)

// 6. Quartz 6/7-Field Cron (?, L, LW, W, #)
ZonedDateTime thirdFri = CronSchedulingKit.nextQuartzExecution(
        "0 0 14 ? * FRI#3 2026", ZonedDateTime.of(2026, 6, 1, 0, 0, 0, 0, ZoneId.of("UTC"))).orElseThrow();

// 7. AWS EventBridge rate() & cron()
List<ZonedDateTime> awsNext = CronSchedulingKit.nextAwsExecutions(
        "rate(5 minutes)", ZonedDateTime.of(2026, 6, 1, 12, 0, 0, 0, ZoneId.of("UTC")), 3);
ValidationResult check = CronSchedulingKit.validateAwsSchedule("cron(0 12 * * ? *)");

// 8. systemd OnCalendar
ZonedDateTime nextSys = CronSchedulingKit.nextSystemdExecution(
        "Mon..Fri 09:00:00", ZonedDateTime.of(2026, 6, 5, 9, 0, 0, 0, ZoneId.of("UTC"))).orElseThrow();

// 9. Multi-Job Schedule Conflict Window Finder
List<ConflictWindow> spikes = CronSchedulingKit.findScheduleConflicts(
        jobExecutionMap, CronSchedulingKit.parseDuration("5m"), 3);

// 10. DST-Safe Zoned Schedule Calculator (America/New_York, Europe/London, etc.)
DstResolution resolved = CronSchedulingKit.resolveDstSafe(
        LocalDateTime.of(2026, 3, 8, 2, 30), ZoneId.of("America/New_York"),
        GapPolicy.SHIFT_TO_TRANSITION_END, OverlapPolicy.PREFER_LATER_OFFSET);
```

## Standalone JAR Extraction Guide
Each skill can also be built and dropped into any Java 21 project as a standalone zero-dependency `.jar`:
```powershell
# Batch 1
.\gradlew.bat :modules:skill-time-working-hours-sla-timer:jar
.\gradlew.bat :modules:skill-time-duration-human-parser:jar
.\gradlew.bat :modules:skill-time-hybrid-logical-clock-hlc:jar
.\gradlew.bat :modules:skill-time-billing-cycle-proration:jar
.\gradlew.bat :modules:skill-time-sla-error-budget-burn-rate:jar

# Batch 2
.\gradlew.bat :modules:skill-time-cron-quartz-7field-parser:jar
.\gradlew.bat :modules:skill-time-cron-aws-rate-schedule:jar
.\gradlew.bat :modules:skill-time-cron-systemd-calendar:jar
.\gradlew.bat :modules:skill-time-cron-conflict-window-finder:jar
.\gradlew.bat :modules:skill-time-cron-timezone-dst-safe-calc:jar
```
Built JAR artifacts are placed under `modules/<skill-name>/build/libs/<skill-name>-2.0.0.jar`.
