package com.msp.time.globalholiday;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.Month;
import java.time.temporal.TemporalAdjusters;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;

/**
 * Rule-based global holiday calendar engine supporting fixed dates, Nth/last weekdays,
 * and weekend observed-day adjustments (Pure Java 21).
 */
public final class GlobalHolidayRuleEngine {

    public enum ObservedPolicy {
        NONE, NEXT_MONDAY, NEAREST_WEEKDAY
    }

    public record Holiday(LocalDate date, String name, boolean observed) {
    }

    public interface HolidayRule {
        Holiday resolve(int year);
    }

    private final List<HolidayRule> rules = new ArrayList<>();

    public GlobalHolidayRuleEngine addFixed(String name, Month month, int day, ObservedPolicy policy) {
        Objects.requireNonNull(name, "name");
        Objects.requireNonNull(month, "month");
        Objects.requireNonNull(policy, "policy");
        rules.add(year -> {
            LocalDate base = LocalDate.of(year, month, day);
            LocalDate adj = applyObserved(base, policy);
            return new Holiday(adj, name, !adj.equals(base));
        });
        return this;
    }

    public GlobalHolidayRuleEngine addNthWeekday(String name, Month month, int ordinal, DayOfWeek dayOfWeek) {
        Objects.requireNonNull(name, "name");
        rules.add(year -> {
            LocalDate d = LocalDate.of(year, month, 1).with(TemporalAdjusters.dayOfWeekInMonth(ordinal, dayOfWeek));
            return new Holiday(d, name, false);
        });
        return this;
    }

    public GlobalHolidayRuleEngine addLastWeekday(String name, Month month, DayOfWeek dayOfWeek) {
        Objects.requireNonNull(name, "name");
        rules.add(year -> {
            LocalDate d = LocalDate.of(year, month, 1).with(TemporalAdjusters.lastInMonth(dayOfWeek));
            return new Holiday(d, name, false);
        });
        return this;
    }

    public List<Holiday> holidaysForYear(int year) {
        return rules.stream()
                .map(r -> r.resolve(year))
                .sorted(Comparator.comparing(Holiday::date).thenComparing(Holiday::name))
                .toList();
    }

    public boolean isHoliday(LocalDate date) {
        Objects.requireNonNull(date, "date");
        return holidaysForYear(date.getYear()).stream().anyMatch(h -> h.date().equals(date));
    }

    public static GlobalHolidayRuleEngine usFederalPreset() {
        return new GlobalHolidayRuleEngine()
                .addFixed("New Year's Day", Month.JANUARY, 1, ObservedPolicy.NEAREST_WEEKDAY)
                .addNthWeekday("Martin Luther King Jr. Day", Month.JANUARY, 3, DayOfWeek.MONDAY)
                .addLastWeekday("Memorial Day", Month.MAY, DayOfWeek.MONDAY)
                .addFixed("Independence Day", Month.JULY, 4, ObservedPolicy.NEAREST_WEEKDAY)
                .addNthWeekday("Labor Day", Month.SEPTEMBER, 1, DayOfWeek.MONDAY)
                .addNthWeekday("Thanksgiving Day", Month.NOVEMBER, 4, DayOfWeek.THURSDAY)
                .addFixed("Christmas Day", Month.DECEMBER, 25, ObservedPolicy.NEAREST_WEEKDAY);
    }

    private static LocalDate applyObserved(LocalDate date, ObservedPolicy policy) {
        DayOfWeek dow = date.getDayOfWeek();
        return switch (policy) {
            case NONE -> date;
            case NEXT_MONDAY -> (dow == DayOfWeek.SATURDAY) ? date.plusDays(2)
                    : (dow == DayOfWeek.SUNDAY) ? date.plusDays(1) : date;
            case NEAREST_WEEKDAY -> (dow == DayOfWeek.SATURDAY) ? date.minusDays(1)
                    : (dow == DayOfWeek.SUNDAY) ? date.plusDays(1) : date;
        };
    }
}
