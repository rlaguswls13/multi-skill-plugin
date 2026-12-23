package com.msp.fin.proratedpay;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.Objects;

/**
 * Pure Java 21 prorated monthly salary calculator for mid-month hires and departures.
 */
public final class ProratedSalaryCalculator {

    private ProratedSalaryCalculator() {
    }

    public static BigDecimal prorate(BigDecimal monthlySalary, int totalDaysInMonth, int workedDays, int scale) {
        Objects.requireNonNull(monthlySalary, "monthlySalary must not be null");
        if (monthlySalary.signum() < 0) {
            throw new IllegalArgumentException("monthlySalary must be >= 0");
        }
        if (totalDaysInMonth <= 0 || workedDays < 0 || workedDays > totalDaysInMonth) {
            throw new IllegalArgumentException("Invalid day counts: worked=" + workedDays + ", total=" + totalDaysInMonth);
        }
        if (workedDays == totalDaysInMonth) {
            return monthlySalary.setScale(scale, RoundingMode.HALF_UP);
        }
        return monthlySalary
                .multiply(BigDecimal.valueOf(workedDays))
                .divide(BigDecimal.valueOf(totalDaysInMonth), scale, RoundingMode.HALF_UP);
    }

    public static BigDecimal prorateByHireDate(BigDecimal monthlySalary, LocalDate hireDate, int scale) {
        Objects.requireNonNull(hireDate, "hireDate must not be null");
        int daysInMonth = hireDate.lengthOfMonth();
        int worked = daysInMonth - hireDate.getDayOfMonth() + 1;
        return prorate(monthlySalary, daysInMonth, worked, scale);
    }
}
