package com.msp.fin.allocator;

import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.Arrays;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class MoneyAllocatorTest {

    @Test
    void allocatesMinorUnitsEvenlyWithoutLosingPennies() {
        long[] shares = MoneyAllocator.allocateEvenly(100L, 3);
        assertArrayEquals(new long[]{34L, 33L, 33L}, shares);
        assertEquals(100L, Arrays.stream(shares).sum());
    }

    @Test
    void allocatesNegativeRefundAmountsEvenly() {
        long[] refundShares = MoneyAllocator.allocateEvenly(-100L, 3);
        assertArrayEquals(new long[]{-34L, -33L, -33L}, refundShares);
        assertEquals(-100L, Arrays.stream(refundShares).sum());
    }

    @Test
    void allocatesByRatiosUsingLargestRemainderMethod() {
        // 100 split by 1:1:1 -> [34, 33, 33]
        assertArrayEquals(new long[]{34L, 33L, 33L}, MoneyAllocator.allocateByRatios(100L, 1, 1, 1));

        // 100 split by 2:3:5 -> exact [20, 30, 50]
        assertArrayEquals(new long[]{20L, 30L, 50L}, MoneyAllocator.allocateByRatios(100L, 2, 3, 5));

        // 100 split by 1:2:4 (sum=7): exact shares 14.285, 28.571, 57.142 -> remainders 2/7, 4/7, 1/7
        // Largest remainder is index 1 (4/7), so [14, 29, 57] = 100
        long[] shares = MoneyAllocator.allocateByRatios(100L, 1, 2, 4);
        assertArrayEquals(new long[]{14L, 29L, 57L}, shares);
        assertEquals(100L, Arrays.stream(shares).sum());
    }

    @Test
    void allocatesBigDecimalAmountsWithExactScaleAndSumInvariant() {
        List<BigDecimal> even = MoneyAllocator.allocateEvenly(new BigDecimal("10.00"), 3, 2);
        assertEquals(List.of(
                new BigDecimal("3.34"),
                new BigDecimal("3.33"),
                new BigDecimal("3.33")), even);

        List<BigDecimal> weighted = MoneyAllocator.allocateByRatios(
                new BigDecimal("100.00"),
                List.of(new BigDecimal("33.33"), new BigDecimal("33.33"), new BigDecimal("33.34")),
                2);
        BigDecimal sum = weighted.stream().reduce(BigDecimal.ZERO, BigDecimal::add);
        assertEquals(0, new BigDecimal("100.00").compareTo(sum));
        assertEquals(new BigDecimal("33.34"), weighted.get(2));
    }

    @Test
    void handlesZeroWeightsAndLargeLongValuesWithoutOverflow() {
        long[] withZero = MoneyAllocator.allocateByRatios(1000L, 0L, 3L, 7L);
        assertArrayEquals(new long[]{0L, 300L, 700L}, withZero);

        long large = 9_000_000_000_000L; // 9 trillion KRW
        long[] split = MoneyAllocator.allocateByRatios(large, 700_000L, 300_000L);
        assertEquals(large, split[0] + split[1]);
        assertEquals(6_300_000_000_000L, split[0]);
        assertEquals(2_700_000_000_000L, split[1]);
    }

    @Test
    void rejectsInvalidInputs() {
        assertThrows(IllegalArgumentException.class, () -> MoneyAllocator.allocateEvenly(100L, 0));
        assertThrows(IllegalArgumentException.class, () -> MoneyAllocator.allocateByRatios(100L));
        assertThrows(IllegalArgumentException.class, () -> MoneyAllocator.allocateByRatios(100L, 0, 0));
        assertThrows(IllegalArgumentException.class, () -> MoneyAllocator.allocateByRatios(100L, -1, 5));
        assertThrows(IllegalArgumentException.class,
                () -> MoneyAllocator.allocateEvenly(new BigDecimal("10.123"), 2, 2));
    }
}
