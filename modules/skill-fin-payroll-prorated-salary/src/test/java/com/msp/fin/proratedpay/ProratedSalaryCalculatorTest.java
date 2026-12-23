package com.msp.fin.proratedpay;

import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class ProratedSalaryCalculatorTest {

    @Test
    void proratesHalfMonthSalary() {
        assertEquals(new BigDecimal("1500000"),
                ProratedSalaryCalculator.prorate(new BigDecimal("3000000"), 30, 15, 0));
    }

    @Test
    void proratesFromHireDateIncludingStartDay() {
        // April has 30 days; hired on April 21 -> 10 worked days
        assertEquals(new BigDecimal("1000.00"),
                ProratedSalaryCalculator.prorateByHireDate(new BigDecimal("3000"), LocalDate.of(2026, 4, 21), 2));
    }

    @Test
    void rejectsOutOfRangeDays() {
        assertThrows(IllegalArgumentException.class,
                () -> ProratedSalaryCalculator.prorate(new BigDecimal("1000"), 30, 31, 0));
    }
}
