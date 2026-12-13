package com.msp.fin.tieredpricing;

import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class TieredPricingCalculatorTest {

    private static final List<PricingTier> UNIT_TIERS = List.of(
            PricingTier.of(1, 100L, "10.00"),
            PricingTier.of(101, 500L, "8.00"),
            PricingTier.unbounded(501, "5.00")
    );

    @Test
    void graduatedPricingBreaksDownAcrossMultipleTiers() {
        // 650 units: 100*10 + 400*8 + 150*5 = 1000 + 3200 + 750 = 4950.00
        PricingQuote quote = TieredPricingCalculator.calculate(PricingModel.GRADUATED, 650, UNIT_TIERS);

        assertEquals(PricingModel.GRADUATED, quote.model());
        assertEquals(650L, quote.totalUnits());
        assertEquals(new BigDecimal("4950.00"), quote.totalAmount());
        assertEquals(3, quote.lineItems().size());
        assertEquals(100L, quote.lineItems().get(0).billedUnits());
        assertEquals(new BigDecimal("1000.00"), quote.lineItems().get(0).lineTotal());
        assertEquals(400L, quote.lineItems().get(1).billedUnits());
        assertEquals(new BigDecimal("3200.00"), quote.lineItems().get(1).lineTotal());
        assertEquals(150L, quote.lineItems().get(2).billedUnits());
        assertEquals(new BigDecimal("750.00"), quote.lineItems().get(2).lineTotal());
    }

    @Test
    void volumePricingAppliesMatchedTierUnitPriceToAllUnits() {
        // 650 units falls in tier 3 ($5.00) -> 650 * 5.00 = 3250.00
        PricingQuote quote = TieredPricingCalculator.calculate(PricingModel.VOLUME, 650, UNIT_TIERS);

        assertEquals(new BigDecimal("3250.00"), quote.totalAmount());
        assertEquals(1, quote.lineItems().size());
        assertEquals(3, quote.lineItems().get(0).tierIndex());
        assertEquals(650L, quote.lineItems().get(0).billedUnits());
        assertEquals(0, new BigDecimal("5.00").compareTo(quote.effectiveUnitPrice()));
    }

    @Test
    void stairStepPricingChargesFlatFeeForMatchedTier() {
        List<PricingTier> stairTiers = List.of(
                PricingTier.stairStep(1, 100L, "29.00"),
                PricingTier.stairStep(101, 500L, "99.00"),
                PricingTier.stairStep(501, null, "249.00")
        );

        PricingQuote quote = TieredPricingCalculator.calculate(PricingModel.STAIR_STEP, 250, stairTiers);

        assertEquals(new BigDecimal("99.00"), quote.totalAmount());
        assertEquals(1, quote.lineItems().size());
        assertEquals(2, quote.lineItems().get(0).tierIndex());
        assertEquals(new BigDecimal("99.00"), quote.lineItems().get(0).flatFee());
    }

    @Test
    void graduatedWithPerTierFlatFeeAndKrwScaleZero() {
        List<PricingTier> krwTiers = List.of(
                PricingTier.of(1, 100L, new BigDecimal("100"), new BigDecimal("5000")),
                PricingTier.of(101, null, new BigDecimal("80"), new BigDecimal("0"))
        );

        // 150 units: Tier 1 (100*100 + 5000 = 15000) + Tier 2 (50*80 = 4000) = 19000 KRW
        PricingQuote quote = TieredPricingCalculator.calculate(
                PricingModel.GRADUATED, 150, krwTiers, 0, RoundingMode.HALF_UP);

        assertEquals(new BigDecimal("19000"), quote.totalAmount());
        assertEquals(2, quote.lineItems().size());
    }

    @Test
    void handlesZeroUnitsGracefully() {
        PricingQuote graduatedZero = TieredPricingCalculator.calculate(PricingModel.GRADUATED, 0, UNIT_TIERS);
        assertEquals(new BigDecimal("0.00"), graduatedZero.totalAmount());
        assertTrue(graduatedZero.lineItems().isEmpty());

        // Stair step with tier starting at 0 charges base fee
        List<PricingTier> freeOrBase = List.of(PricingTier.stairStep(0, 100L, "19.00"));
        PricingQuote stairZero = TieredPricingCalculator.calculate(PricingModel.STAIR_STEP, 0, freeOrBase);
        assertEquals(new BigDecimal("19.00"), stairZero.totalAmount());
    }

    @Test
    void rejectsOverlappingOrInvalidTiersAndNegativeUnits() {
        assertThrows(IllegalArgumentException.class, () -> TieredPricingCalculator.calculate(
                PricingModel.GRADUATED, -1, UNIT_TIERS));

        List<PricingTier> overlapping = List.of(
                PricingTier.of(1, 100L, "10.00"),
                PricingTier.of(100, 200L, "8.00")
        );
        assertThrows(IllegalArgumentException.class, () -> TieredPricingCalculator.calculate(
                PricingModel.GRADUATED, 50, overlapping));

        List<PricingTier> midUnbounded = List.of(
                PricingTier.unbounded(1, "10.00"),
                PricingTier.of(101, 200L, "8.00")
        );
        assertThrows(IllegalArgumentException.class, () -> TieredPricingCalculator.calculate(
                PricingModel.VOLUME, 50, midUnbounded));
    }
}
