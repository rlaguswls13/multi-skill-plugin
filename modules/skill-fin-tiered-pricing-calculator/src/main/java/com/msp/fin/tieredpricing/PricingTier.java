package com.msp.fin.tieredpricing;

import java.math.BigDecimal;
import java.util.Objects;

/**
 * Inclusive unit-range pricing tier definition.
 *
 * @param minUnits  inclusive lower bound ({@code >= 0})
 * @param maxUnits  inclusive upper bound, or {@code null} for unbounded (infinity)
 * @param unitPrice per-unit price for {@link PricingModel#GRADUATED} / {@link PricingModel#VOLUME}
 * @param flatFee   fixed flat fee for this tier (primary charge for {@link PricingModel#STAIR_STEP},
 *                  or optional base fee added to unit charges for {@code GRADUATED}/{@code VOLUME})
 */
public record PricingTier(
        long minUnits,
        Long maxUnits,
        BigDecimal unitPrice,
        BigDecimal flatFee
) {
    public PricingTier {
        if (minUnits < 0) {
            throw new IllegalArgumentException("minUnits must be >= 0");
        }
        if (maxUnits != null && maxUnits < minUnits) {
            throw new IllegalArgumentException("maxUnits must be >= minUnits");
        }
        unitPrice = unitPrice == null ? BigDecimal.ZERO : unitPrice;
        flatFee = flatFee == null ? BigDecimal.ZERO : flatFee;
        if (unitPrice.compareTo(BigDecimal.ZERO) < 0) {
            throw new IllegalArgumentException("unitPrice must be >= 0");
        }
        if (flatFee.compareTo(BigDecimal.ZERO) < 0) {
            throw new IllegalArgumentException("flatFee must be >= 0");
        }
    }

    public static PricingTier of(long minUnits, Long maxUnits, String unitPrice) {
        Objects.requireNonNull(unitPrice, "unitPrice must not be null");
        return new PricingTier(minUnits, maxUnits, new BigDecimal(unitPrice), BigDecimal.ZERO);
    }

    public static PricingTier of(long minUnits, Long maxUnits, BigDecimal unitPrice, BigDecimal flatFee) {
        return new PricingTier(minUnits, maxUnits, unitPrice, flatFee);
    }

    public static PricingTier unbounded(long minUnits, String unitPrice) {
        return of(minUnits, null, unitPrice);
    }

    public static PricingTier stairStep(long minUnits, Long maxUnits, String flatFee) {
        Objects.requireNonNull(flatFee, "flatFee must not be null");
        return new PricingTier(minUnits, maxUnits, BigDecimal.ZERO, new BigDecimal(flatFee));
    }

    public boolean contains(long units) {
        return units >= minUnits && (maxUnits == null || units <= maxUnits);
    }
}
