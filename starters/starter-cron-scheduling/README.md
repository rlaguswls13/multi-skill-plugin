# ⏱️ starter-cron-scheduling

> **Scheduling, Cron, Calendar, Timezone & SLA Starter Bundle — 15 Zero-Dependency Java 21 Time, Cron, iCalendar/RRULE, Overlap, Free/Busy, Shift/On-Call & SRE Modules**

Zero-dependency Java 21 domain starter aggregating 15 single-purpose time, cron, calendar, timezone, distributed clock, billing, roster, and SRE modules behind the unified `CronSchedulingKit` facade.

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

### Batch 3 (iCalendar RFC 5545, RRULE/EXDATE/RDATE, Interval Tree, Free/Busy, Shift & On-Call Roster)
- `skill-time-ical-vevent-rfc5545-codec` — RFC 5545 iCalendar (`.ics`) `VCALENDAR`/`VEVENT`/`VALARM` parser and builder with UTF-8 75-octet line folding/unfolding and Section 3.3.11 text escaping
- `skill-time-rrule-exdate-expander` — RFC 5545 `RRULE` (`DAILY`/`WEEKLY`/`MONTHLY`/`YEARLY`, `INTERVAL`, `COUNT`, `UNTIL`, `BYDAY`, `BYMONTHDAY`, `BYMONTH`, `WKST`) + `RDATE` + `EXDATE` expander with deduplication & sorting
- `skill-time-interval-tree-overlap` — Balanced AVL-augmented Interval Tree (`O(log N + K)` point/range overlap queries, `O(log N)` existence check, all overlapping pairs, peak concurrency)
- `skill-time-free-busy-slot-finder` — Multi-attendee calendar free/busy intersection and available meeting slot finder with cross-timezone working windows, before/after buffers, and stepped candidate slots
- `skill-time-shift-rotation-roster` — Cyclic shift rotation (Day/Night/Off/Rest) & fairness-aware On-Call roster scheduler with PTO exclusions, manual overrides, and hour-balance summary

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

// 11. RFC 5545 iCalendar (.ics) VEVENT / VALARM Codec
String ics = CronSchedulingKit.writeIcal(IcalCalendar.ofEvent(IcalEvent.builder()
        .uid("standup@msp.com")
        .dtStart(ZonedDateTime.of(2026, 6, 1, 10, 0, 0, 0, ZoneId.of("Asia/Seoul")))
        .dtEnd(ZonedDateTime.of(2026, 6, 1, 10, 30, 0, 0, ZoneId.of("Asia/Seoul")))
        .summary("Weekly Standup")
        .rrule("FREQ=WEEKLY;BYDAY=MO,WE;COUNT=4")
        .addAlarm(IcalAlarm.display("-PT10M", "Standup soon"))
        .build()));
IcalCalendar parsedCal = CronSchedulingKit.parseIcal(ics);

// 12. RRULE + EXDATE + RDATE Recurrence Expander
List<ZonedDateTime> occurrences = CronSchedulingKit.expandRRule(
        parsedCal.events().get(0).dtStart(), "FREQ=WEEKLY;BYDAY=MO,WE;COUNT=4",
        List.of(ZonedDateTime.of(2026, 6, 5, 10, 0, 0, 0, ZoneId.of("Asia/Seoul"))),
        List.of(ZonedDateTime.of(2026, 6, 3, 10, 0, 0, 0, ZoneId.of("Asia/Seoul"))),
        null, null, 100);

// 13. Balanced Interval Tree Overlap Engine (O(log N))
IntervalTree<String> tree = CronSchedulingKit.createIntervalTree();
tree.insert(Instant.parse("2026-06-01T09:00:00Z"), Instant.parse("2026-06-01T10:00:00Z"), "Room-A");
List<TimeInterval<String>> overlapping = tree.queryPoint(Instant.parse("2026-06-01T09:30:00Z"));

// 14. Multi-Attendee Free/Busy Meeting Slot Finder
List<TimeSlot> freeWindows = CronSchedulingKit.findAvailableMeetingWindows(SlotSearchRequest.builder()
        .window(Instant.parse("2026-06-01T09:00:00Z"), Instant.parse("2026-06-01T17:00:00Z"))
        .meetingDuration(Duration.ofMinutes(45))
        .bufferBefore(Duration.ofMinutes(15))
        .addAttendee(AttendeeCalendar.of("alice", List.of(
                TimeSlot.of(Instant.parse("2026-06-01T09:00:00Z"), Instant.parse("2026-06-01T10:00:00Z")))))
        .build());

// 15. Shift Rotation & On-Call Roster Scheduler
RosterPlan roster = CronSchedulingKit.generateShiftRoster(
        LocalDate.of(2026, 6, 1), LocalDate.of(2026, 6, 8),
        List.of("Team-A", "Team-B", "Team-C", "Team-D"),
        List.of(ShiftType.day(12.0), ShiftType.night(12.0), ShiftType.off(), ShiftType.rest()),
        1, List.of());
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

# Batch 3
.\gradlew.bat :modules:skill-time-ical-vevent-rfc5545-codec:jar
.\gradlew.bat :modules:skill-time-rrule-exdate-expander:jar
.\gradlew.bat :modules:skill-time-interval-tree-overlap:jar
.\gradlew.bat :modules:skill-time-free-busy-slot-finder:jar
.\gradlew.bat :modules:skill-time-shift-rotation-roster:jar
```
Built JAR artifacts are placed under `modules/<skill-name>/build/libs/<skill-name>-2.0.0.jar`.


---

## Batch 4 Extended Modules (16–20 — Total 20 Modules)
- `skill-time-escalation-policy-timer` (`com.msp.time.escalation`) — Multi-tier incident escalation timer (`L1 -> L2 -> L3`)
- `skill-time-holiday-global-rule-engine` (`com.msp.time.globalholiday`) — Rule-based global holiday engine (fixed/Nth-weekday/observed shifts)
- `skill-time-kr-sexagenary-ganji-calc` (`com.msp.time.ganji`) — Korean 60-year Sexagenary cycle (간지/띠/오행) calculator
- `skill-time-age-kr-man-age-calculator` (`com.msp.time.krage`) — Korean statutory Man-Age (만 나이), Year-Age & Next Birthday D-Day
- `skill-time-trial-grace-period-tracker` (`com.msp.time.trialgrace`) — SaaS trial, grace-period & expiration lifecycle tracker


---

## Batch 5 확장 모듈 (+5개 → 총 25모듈 통합)

| # | 모듈명 | 핵심 클래스 | 주요 기능 |
| :---: | --- | --- | --- |
| 21 | `skill-time-iso8601-interval-codec` | `Iso8601IntervalCodec` | ISO-8601 시간 구간(`start/end`, `start/dur`, `dur/end`) 코덱 |
| 22 | `skill-time-epoch-unit-auto-detector` | `EpochUnitDetector` | 초/밀리초/마이크로초/나노초 Epoch 자동 판별·변환기 |
| 23 | `skill-time-lamport-vector-clock` | `LamportVectorClock` | 분산 Lamport 논리 시계 및 Vector Clock 인과관계 비교기 |
| 24 | `skill-time-ntp-sntp-packet-codec` | `SntpPacketCodec` | RFC 4330 SNTP/NTP 48바이트 바이너리 패킷 코덱 |
| 25 | `skill-time-monotonic-clock-abstraction` | `MonotonicClock` | 단조 증가 시계 추상화 및 결정론적 `Fake` 테스트 시계 |


## Batch 6 추가 모듈 (총 30개 모듈)
- `skill-time-sliding-calendar-bucket`: 타임존 인식 시/일/주/월 슬라이딩 캘린더 버킷 생성기 (`CronSchedulingKit.calendarBucketOf()`)
- `skill-time-retention-tier-policy`: GFS(일간·주간·월간) 스냅샷 보존·정리 정책 평가기 (`CronSchedulingKit.retentionTierPolicy()`)
- `skill-time-deadline-budget-splitter`: 분산 RPC 홉별 가중치 기반 데드라인 예산 분배기 (`CronSchedulingKit.splitDeadlineBudget()`)
- `skill-time-maintenance-window-planner`: 블랙아웃 제외 정기 점검 윈도우 플래너 (`CronSchedulingKit.maintenanceWindowPlanner()`)
- `skill-time-countdown-milestone-tracker`: 마감 카운트다운·진척률·초과 상태 마일스톤 추적기 (`CronSchedulingKit.milestoneTracker()`)

## Batch 7 Expansion (Modules #31–#35)
- `skill-time-workweek-iso8601-calculator`: `CronSchedulingKit.isoWeekDate(date)` — ISO-8601 주차(`YYYY-Www-D`) 변환 및 분기 경계 계산기
- `skill-time-fiscal-quarter-445-calendar`: `CronSchedulingKit.fiscal445Calendar(...)` — 리테일/회계 4-4-5, 4-5-4 회계 캘린더 계산기
- `skill-time-market-trading-hours-krx`: `CronSchedulingKit.marketSession(...)` — KRX/NYSE 주식시장 개장·폐장·동시호가 시간 판별기
- `skill-time-sunrise-sunset-solar-calc`: `CronSchedulingKit.solarTimes(lat, lon, date)` — 위경도·날짜 기반 일출·일몰·남중 시각 계산기
- `skill-time-moon-phase-calculator`: `CronSchedulingKit.moonPhase(date)` — 날짜 기반 월령·조도·달의 위상 계산기


## Batch 8 Expansion (Modules #36–#40)
- `skill-time-timezone-abbreviation-map`: `CronSchedulingKit.resolveTimezoneAbbreviation(...)` — KST/EST/PST/CST/IST 모호성 해소 타임존 약어 매퍼
- `skill-time-dst-transition-auditor`: `CronSchedulingKit.auditDstTransitions(...)` — 연도/타임존별 서머타임 전환 시각 목록 추출기
- `skill-time-fuzzy-date-parser-multi`: `CronSchedulingKit.parseFuzzyDate(...)` — 비정형 날짜 문자열(`2026.11.19`, `Nov 19th, 2026`, 한글) 다중 파서
- `skill-time-relative-expression-parser`: `CronSchedulingKit.resolveRelativeDate(...)` — 상대 날짜 표현(`next monday`, `-7d`, `end of month`) 해석기
- `skill-time-stopwatch-lap-percentile`: `CronSchedulingKit.newLapStopwatch(...)` — 구간별 랩타임 및 P50/P95/P99 통계 스톱워치

## Batch 9 Expansion (Modules #41–#45)
- `skill-time-canary-rollout-schedule`: `CronSchedulingKit.newCanaryRolloutScheduler(...)` — 카나리 배포 단계별 시간·비율 자동 승격 스케줄러
- `skill-time-mtbf-mttr-reliability-calc`: `CronSchedulingKit.calculateMtbfMttr(...)` — 장애 이력 기반 MTBF/MTTR/가용률 신뢰성 지표 계산기
- `skill-time-batch-window-watermark`: `CronSchedulingKit.newWatermarkTracker(...)` — 지연 도착 허용 스트림 워터마크 추적기
- `skill-time-session-window-merger`: `CronSchedulingKit.mergeSessionWindows(...)` — 비활성 갭 기반 사용자 세션 윈도우 병합기
- `skill-time-tumbling-hopping-window`: `CronSchedulingKit.assignTumblingWindow(...)` — 고정(Tumbling) 및 중첩(Hopping) 시간 윈도우 할당기

## Batch 10 Expansion (Modules #46–#50 — 50 Modules Complete)
- `skill-time-rate-schedule-ramp-up`: `CronSchedulingKit.newRateRampUp(...)` — LINEAR/EXPONENTIAL/STEP 트래픽 램프업 스케줄러
- `skill-time-cron-expression-compressor`: `CronSchedulingKit.compressCron5(...)` — 5필드 크론 표현식 범위/스텝 압축기
- `skill-time-date-mask-redactor`: `CronSchedulingKit.redactBirthDate(...)` — 생년월일 마스킹·연령대·연대 일반화기
- `skill-time-payroll-overtime-splitter`: `CronSchedulingKit.splitPayrollShift(...)` — 정규/연장/야간/휴일 근무시간 분리기
- `skill-time-appointment-reminder-queue`: `CronSchedulingKit.newAppointmentReminderQueue()` — 다중 리드타임 우선순위 알림 큐
