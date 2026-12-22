package com.msp.time.fiscal445;

import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.Objects;

/**
 * Retail & accounting 4-4-5, 4-5-4, and 5-4-4 fiscal calendar calculator mapping dates
 * into fiscal year, quarter (1–4), period (1–12), and week-in-period.
 */
public final class FiscalQuarter445Calendar {

    public enum Pattern {
        P_4_4_5(new int[]{4, 4, 5}),
        P_4_5_4(new int[]{4, 5, 4}),
        P_5_4_4(new int[]{5, 4, 4});

        private final int[] weeksPerQuarterPeriod;

        Pattern(int[] weeksPerQuarterPeriod) {
            this.weeksPerQuarterPeriod = weeksPerQuarterPeriod;
        }

        public int weeksInPeriod(int period1To12) {
            return weeksPerQuarterPeriod[(period1To12 - 1) % 3];
        }
    }

    public record FiscalDate(int fiscalYear, int quarter, int period, int weekOfYear, int weekInPeriod) {}

    private final int baseFiscalYear;
    private final LocalDate baseFiscalYearStart;
    private final Pattern pattern;

    public FiscalQuarter445Calendar(int baseFiscalYear, LocalDate baseFiscalYearStart, Pattern pattern) {
        this.baseFiscalYear = baseFiscalYear;
        this.baseFiscalYearStart = Objects.requireNonNull(baseFiscalYearStart, "baseFiscalYearStart cannot be null");
        this.pattern = Objects.requireNonNull(pattern, "pattern cannot be null");
    }

    public FiscalDate resolve(LocalDate date) {
        Objects.requireNonNull(date, "date cannot be null");
        long days = ChronoUnit.DAYS.between(baseFiscalYearStart, date);
        if (days < 0) {
            throw new IllegalArgumentException("Date precedes base fiscal year start: " + date);
        }
        long totalWeeks = days / 7;
        int yearOffset = (int) (totalWeeks / 52);
        int weekOfYear = (int) (totalWeeks % 52) + 1;

        int remaining = weekOfYear;
        int period = 1;
        while (period <= 12) {
            int w = pattern.weeksInPeriod(period);
            if (remaining <= w) {
                break;
            }
            remaining -= w;
            period++;
        }
        int quarter = ((period - 1) / 3) + 1;
        return new FiscalDate(baseFiscalYear + yearOffset, quarter, period, weekOfYear, remaining);
    }

    public LocalDate periodStart(int fiscalYear, int period) {
        if (fiscalYear < baseFiscalYear || period < 1 || period > 12) {
            throw new IllegalArgumentException("Invalid fiscalYear or period");
        }
        int weeksBefore = (fiscalYear - baseFiscalYear) * 52;
        for (int p = 1; p < period; p++) {
            weeksBefore += pattern.weeksInPeriod(p);
        }
        return baseFiscalYearStart.plusWeeks(weeksBefore);
    }
}
