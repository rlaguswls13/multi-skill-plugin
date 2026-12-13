package com.msp.fin.tieredpricing;

import java.math.BigDecimal;
import java.math.MathContext;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/**
 * Pure Java 21 {@link BigDecimal} tiered pricing calculator supporting
 * {@link PricingModel#GRADUATED} (누진), {@link PricingModel#VOLUME} (전체 볼륨 단가),
 * and {@link PricingModel#STAIR_STEP} (구간 정액) SaaS billing models.
 */
public final class TieredPricingCalculator {

    private static final MathContext MC = MathContext.DECIMAL128;

    private TieredPricingCalculator() {
    }

    /**
     * Calculates a pricing quote with default scale 2 and {@link RoundingMode#HALF_UP}.
     */
    public static PricingQuote calculate(PricingModel model, long units, List<PricingTier> tiers) {
        return calculate(model, units, tiers, 2, RoundingMode.HALF_UP);
    }

    /**
     * Calculates a pricing quote with explicit monetary scale and rounding mode.
     */
    public static PricingQuote calculate(
            PricingModel model,
            long units,
            List<PricingTier> tiers,
            int scale,
            RoundingMode roundingMode
    ) {
        Objects.requireNonNull(model, "model must not be null");
        Objects.requireNonNull(tiers, "tiers must not be null");
        Objects.requireNonNull(roundingMode, "roundingMode must not be null");
        if (units < 0) {
            throw new IllegalArgumentException("units must be >= 0");
        }
        if (tiers.isEmpty()) {
            throw new IllegalArgumentException("tiers must not be empty");
        }
        if (scale < 0) {
            throw new IllegalArgumentException("scale must be >= 0");
        }
        validateTiers(tiers);

        BigDecimal zero = BigDecimal.ZERO.setScale(scale, roundingMode);
        if (units == 0) {
            if (model == PricingModel.STAIR_STEP && tiers.get(0).contains(0)) {
                PricingTier tier = tiers.get(0);
                BigDecimal fee = resolveStairStepFee(tier).setScale(scale, roundingMode);
                TierLineItem item = new TierLineItem(1, tier.minUnits(), tier.maxUnits(), 0L, zero, fee, fee);
                return new PricingQuote(model, 0L, fee, zero, List.of(item));
            }
            return new PricingQuote(model, 0L, zero, zero, List.of());
        }

        return switch (model) {
            case GRADUATED -> calculateGraduated(units, tiers, scale, roundingMode);
            case VOLUME -> calculateVolume(units, tiers, scale, roundingMode);
            case STAIR_STEP -> calculateStairStep(units, tiers, scale, roundingMode);
        };
    }

    private static PricingQuote calculateGraduated(
            long units, List<PricingTier> tiers, int scale, RoundingMode roundingMode
    ) {
        List<TierLineItem> items = new ArrayList<>();
        BigDecimal total = BigDecimal.ZERO.setScale(scale, roundingMode);

        for (int i = 0; i < tiers.size(); i++) {
            PricingTier tier = tiers.get(i);
            long lowerExclusive = tier.minUnits() == 0 ? 0L : tier.minUnits() - 1L;
            if (units <= lowerExclusive) {
                break;
            }
            long upper = tier.maxUnits() == null ? units : Math.min(units, tier.maxUnits());
            long billedUnits = upper - lowerExclusive;
            if (billedUnits <= 0) {
                continue;
            }

            BigDecimal lineTotal = tier.unitPrice()
                    .multiply(BigDecimal.valueOf(billedUnits), MC)
                    .add(tier.flatFee(), MC)
                    .setScale(scale, roundingMode);
            items.add(new TierLineItem(
                    i + 1,
                    tier.minUnits(),
                    tier.maxUnits(),
                    billedUnits,
                    tier.unitPrice(),
                    tier.flatFee().setScale(scale, roundingMode),
                    lineTotal
            ));
            total = total.add(lineTotal);
        }

        BigDecimal effectiveUnitPrice = total.divide(BigDecimal.valueOf(units), scale + 2, roundingMode);
        return new PricingQuote(PricingModel.GRADUATED, units, total, effectiveUnitPrice, items);
    }

    private static PricingQuote calculateVolume(
            long units, List<PricingTier> tiers, int scale, RoundingMode roundingMode
    ) {
        int matchedIndex = findMatchingTierIndex(units, tiers);
        PricingTier tier = tiers.get(matchedIndex);

        BigDecimal lineTotal = tier.unitPrice()
                .multiply(BigDecimal.valueOf(units), MC)
                .add(tier.flatFee(), MC)
                .setScale(scale, roundingMode);
        TierLineItem item = new TierLineItem(
                matchedIndex + 1,
                tier.minUnits(),
                tier.maxUnits(),
                units,
                tier.unitPrice(),
                tier.flatFee().setScale(scale, roundingMode),
                lineTotal
        );
        BigDecimal effectiveUnitPrice = lineTotal.divide(BigDecimal.valueOf(units), scale + 2, roundingMode);
        return new PricingQuote(PricingModel.VOLUME, units, lineTotal, effectiveUnitPrice, List.of(item));
    }

    private static PricingQuote calculateStairStep(
            long units, List<PricingTier> tiers, int scale, RoundingMode roundingMode
    ) {
        int matchedIndex = findMatchingTierIndex(units, tiers);
        PricingTier tier = tiers.get(matchedIndex);

        BigDecimal fee = resolveStairStepFee(tier).setScale(scale, roundingMode);
        TierLineItem item = new TierLineItem(
                matchedIndex + 1,
                tier.minUnits(),
                tier.maxUnits(),
                units,
                BigDecimal.ZERO.setScale(scale, roundingMode),
                fee,
                fee
        );
        BigDecimal effectiveUnitPrice = fee.divide(BigDecimal.valueOf(units), scale + 2, roundingMode);
        return new PricingQuote(PricingModel.STAIR_STEP, units, fee, effectiveUnitPrice, List.of(item));
    }

    private static BigDecimal resolveStairStepFee(PricingTier tier) {
        return tier.flatFee().compareTo(BigDecimal.ZERO) > 0 ? tier.flatFee() : tier.unitPrice();
    }

    private static int findMatchingTierIndex(long units, List<PricingTier> tiers) {
        for (int i = 0; i < tiers.size(); i++) {
            if (tiers.get(i).contains(units)) {
                return i;
            }
        }
        throw new IllegalArgumentException("No pricing tier covers units=" + units);
    }

    private static void validateTiers(List<PricingTier> tiers) {
        for (int i = 0; i < tiers.size(); i++) {
            PricingTier current = Objects.requireNonNull(tiers.get(i), "tier element must not be null");
            if (i < tiers.size() - 1 && current.maxUnits() == null) {
                throw new IllegalArgumentException("Only the final tier may have an unbounded maxUnits (null)");
            }
            if (i > 0) {
                PricingTier prev = tiers.get(i - 1);
                if (current.minUnits() <= prev.maxUnits()) {
                    throw new IllegalArgumentException(
                            "Tiers must be strictly ascending and non-overlapping at index " + i);
                }
            }
        }
    }
}
