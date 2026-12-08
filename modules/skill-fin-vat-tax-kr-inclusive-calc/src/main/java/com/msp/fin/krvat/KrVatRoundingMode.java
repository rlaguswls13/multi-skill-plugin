package com.msp.fin.krvat;

import java.math.RoundingMode;

/**
 * Rounding policy for Korean VAT calculations.
 */
public enum KrVatRoundingMode {
    /** Truncates toward negative infinity (원단위 미만 절사 on positive KRW amounts). */
    FLOOR(RoundingMode.FLOOR),
    /** Standard half-up rounding (사사오입). */
    HALF_UP(RoundingMode.HALF_UP),
    /** Banker's rounding (half-to-even, 오사오입). */
    BANKERS(RoundingMode.HALF_EVEN);

    private final RoundingMode javaRoundingMode;

    KrVatRoundingMode(RoundingMode javaRoundingMode) {
        this.javaRoundingMode = javaRoundingMode;
    }

    public RoundingMode toJavaRoundingMode() {
        return javaRoundingMode;
    }
}
