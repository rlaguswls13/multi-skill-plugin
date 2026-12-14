package com.msp.fin.depreciation;

import org.junit.jupiter.api.Test;

import java.math.BigDecimal;

import static org.junit.jupiter.api.Assertions.*;

class AssetDepreciationCalcTest {

    @Test
    void computesStraightLineScheduleReconcilingToSalvageValue() {
        var rows = AssetDepreciationCalc.schedule(
                new BigDecimal("10000"), new BigDecimal("1000"), 3, AssetDepreciationCalc.Method.STRAIGHT_LINE);
        assertEquals(3, rows.size());
        assertEquals(new BigDecimal("3000.00"), rows.get(0).depreciation());
        assertEquals(new BigDecimal("1000.00"), rows.get(2).endingBookValue());
        assertEquals(new BigDecimal("9000.00"), rows.get(2).accumulated());
    }

    @Test
    void computesDoubleDecliningAndSydSchedules() {
        var ddb = AssetDepreciationCalc.schedule(
                new BigDecimal("10000"), new BigDecimal("1000"), 4, AssetDepreciationCalc.Method.DOUBLE_DECLINING);
        assertEquals(new BigDecimal("5000.00"), ddb.get(0).depreciation());
        assertEquals(new BigDecimal("1000.00"), ddb.get(3).endingBookValue());

        var syd = AssetDepreciationCalc.schedule(
                new BigDecimal("10000"), new BigDecimal("1000"), 3, AssetDepreciationCalc.Method.SUM_OF_YEARS_DIGITS);
        assertEquals(new BigDecimal("4500.00"), syd.get(0).depreciation());
        assertEquals(new BigDecimal("1000.00"), syd.get(2).endingBookValue());
    }

    @Test
    void rejectsInvalidCostOrLife() {
        assertThrows(IllegalArgumentException.class, () -> AssetDepreciationCalc.schedule(
                new BigDecimal("100"), new BigDecimal("200"), 3, AssetDepreciationCalc.Method.STRAIGHT_LINE));
    }
}
