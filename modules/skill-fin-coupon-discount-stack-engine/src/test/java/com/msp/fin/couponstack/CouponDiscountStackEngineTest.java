package com.msp.fin.couponstack;

import com.msp.fin.couponstack.CouponDiscountStackEngine.Coupon;
import com.msp.fin.couponstack.CouponDiscountStackEngine.DiscountType;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class CouponDiscountStackEngineTest {

    @Test
    void stacksEligibleCouponsInPriorityOrderWithCaps() {
        var c1 = new Coupon("PCT10", DiscountType.PERCENTAGE_BPS, 1000, 10_000, 5_000, true, 1);
        var c2 = new Coupon("FLAT2000", DiscountType.FIXED_AMOUNT, 2_000, 10_000, 0, true, 2);
        var res = CouponDiscountStackEngine.apply(40_000, List.of(c2, c1));
        assertEquals(6_000, res.totalDiscount()); // 4000 (10%) + 2000
        assertEquals(34_000, res.finalAmount());
        assertEquals(2, res.applied().size());
        assertEquals("PCT10", res.applied().get(0).code());
    }

    @Test
    void picksExclusiveCouponWhenBetterThanStackedTotal() {
        var stack1 = new Coupon("S1", DiscountType.FIXED_AMOUNT, 2_000, 0, 0, true, 1);
        var excl = new Coupon("VIP50", DiscountType.PERCENTAGE_BPS, 5000, 0, 10_000, false, 1);
        var res = CouponDiscountStackEngine.apply(20_000, List.of(stack1, excl));
        assertEquals(10_000, res.totalDiscount());
        assertEquals(1, res.applied().size());
        assertEquals("VIP50", res.applied().get(0).code());
    }

    @Test
    void clampsFinalPriceAtZeroAndRespectsMinOrderThreshold() {
        var belowMin = new Coupon("HIGHMIN", DiscountType.FIXED_AMOUNT, 5_000, 50_000, 0, true, 1);
        var huge = new Coupon("HUGE", DiscountType.FIXED_AMOUNT, 99_000, 0, 0, true, 2);
        var res = CouponDiscountStackEngine.apply(10_000, List.of(belowMin, huge));
        assertEquals(10_000, res.totalDiscount());
        assertEquals(0, res.finalAmount());
        assertEquals(1, res.applied().size());
    }
}
