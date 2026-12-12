package com.msp.fin.krincometax;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/**
 * Pure Java 21 Korean progressive comprehensive income tax (종합소득세) calculator.
 * <p>
 * Default schedule implements the 8 statutory brackets (6% ~ 45%) with standard
 * progressive deductions (누진공제액) and 10% local income tax (지방소득세), plus
 * support for custom bracket schedules.
 */
public final class KoreanIncomeTaxCalculator {

    private static final BigDecimal DEFAULT_LOCAL_TAX_RATIO = new BigDecimal("0.10");
    private static final int RATE_SCALE = 6;

    private static final List<TaxBracket> STANDARD_BRACKETS = List.of(
            new TaxBracket(0L, 14_000_000L, new BigDecimal("0.06"), 0L),
            new TaxBracket(14_000_000L, 50_000_000L, new BigDecimal("0.15"), 1_260_000L),
            new TaxBracket(50_000_000L, 88_000_000L, new BigDecimal("0.24"), 5_760_000L),
            new TaxBracket(88_000_000L, 150_000_000L, new BigDecimal("0.35"), 15_440_000L),
            new TaxBracket(150_000_000L, 300_000_000L, new BigDecimal("0.38"), 19_940_000L),
            new TaxBracket(300_000_000L, 500_000_000L, new BigDecimal("0.40"), 25_940_000L),
            new TaxBracket(500_000_000L, 1_000_000_000L, new BigDecimal("0.42"), 35_940_000L),
            new TaxBracket(1_000_000_000L, null, new BigDecimal("0.45"), 65_940_000L)
    );

    private static final KoreanIncomeTaxCalculator STANDARD_INSTANCE =
            new KoreanIncomeTaxCalculator(STANDARD_BRACKETS, DEFAULT_LOCAL_TAX_RATIO);

    private final List<TaxBracket> brackets;
    private final BigDecimal localTaxRatio;

    private KoreanIncomeTaxCalculator(List<TaxBracket> brackets, BigDecimal localTaxRatio) {
        this.brackets = List.copyOf(brackets);
        this.localTaxRatio = localTaxRatio;
    }

    /**
     * Returns the standard Korean 8-bracket comprehensive income tax calculator (6% ~ 45%, 10% local tax).
     */
    public static KoreanIncomeTaxCalculator standard() {
        return STANDARD_INSTANCE;
    }

    /**
     * Creates a calculator with a custom contiguous bracket schedule and local tax ratio.
     */
    public static KoreanIncomeTaxCalculator custom(List<TaxBracket> brackets, BigDecimal localTaxRatio) {
        Objects.requireNonNull(brackets, "brackets must not be null");
        Objects.requireNonNull(localTaxRatio, "localTaxRatio must not be null");
        if (brackets.isEmpty()) {
            throw new IllegalArgumentException("brackets must not be empty");
        }
        if (localTaxRatio.signum() < 0 || localTaxRatio.compareTo(BigDecimal.ONE) > 0) {
            throw new IllegalArgumentException("localTaxRatio must be in [0, 1]: " + localTaxRatio);
        }

        long expectedLower = 0L;
        for (int i = 0; i < brackets.size(); i++) {
            TaxBracket b = Objects.requireNonNull(brackets.get(i), "bracket element must not be null");
            if (b.lowerBoundExclusive() != expectedLower) {
                throw new IllegalArgumentException(
                        "Brackets must be contiguous starting at 0; expected lowerBound "
                                + expectedLower + " at index " + i + " but got " + b.lowerBoundExclusive());
            }
            if (b.upperBoundInclusive() == null) {
                if (i != brackets.size() - 1) {
                    throw new IllegalArgumentException("Only the last bracket may be open-ended");
                }
            } else {
                expectedLower = b.upperBoundInclusive();
            }
        }
        if (brackets.get(brackets.size() - 1).upperBoundInclusive() != null) {
            throw new IllegalArgumentException("The top bracket must be open-ended (upperBoundInclusive == null)");
        }

        return new KoreanIncomeTaxCalculator(brackets, localTaxRatio);
    }

    public List<TaxBracket> brackets() {
        return brackets;
    }

    public BigDecimal localTaxRatio() {
        return localTaxRatio;
    }

    /**
     * Computes progressive comprehensive income tax for the given taxable base (과세표준, KRW).
     */
    public IncomeTaxReport calculate(long taxableBase) {
        if (taxableBase < 0) {
            throw new IllegalArgumentException("taxableBase must not be negative: " + taxableBase);
        }
        if (taxableBase == 0L) {
            BigDecimal zeroRate = BigDecimal.ZERO.setScale(RATE_SCALE, RoundingMode.HALF_UP);
            return new IncomeTaxReport(
                    0L, 0L, 0L, 0L,
                    BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP),
                    zeroRate,
                    zeroRate,
                    0,
                    List.of());
        }

        int appliedIndex = -1;
        TaxBracket appliedBracket = null;
        List<BracketAllocation> breakdown = new ArrayList<>();

        for (int i = 0; i < brackets.size(); i++) {
            TaxBracket b = brackets.get(i);
            if (taxableBase <= b.lowerBoundExclusive()) {
                break;
            }
            long upper = b.upperBoundInclusive() == null ? taxableBase : Math.min(taxableBase, b.upperBoundInclusive());
            long slice = upper - b.lowerBoundExclusive();
            long sliceTax = BigDecimal.valueOf(slice)
                    .multiply(b.rate())
                    .setScale(0, RoundingMode.DOWN)
                    .longValueExact();
            breakdown.add(new BracketAllocation(i + 1, slice, b.rate(), sliceTax));

            if (b.contains(taxableBase)) {
                appliedIndex = i + 1;
                appliedBracket = b;
            }
        }

        if (appliedBracket == null) {
            throw new IllegalStateException("No bracket matched taxableBase: " + taxableBase);
        }

        long nationalTax = Math.max(0L, BigDecimal.valueOf(taxableBase)
                .multiply(appliedBracket.rate())
                .subtract(BigDecimal.valueOf(appliedBracket.progressiveDeduction()))
                .setScale(0, RoundingMode.DOWN)
                .longValueExact());

        long localTax = BigDecimal.valueOf(nationalTax)
                .multiply(localTaxRatio)
                .setScale(0, RoundingMode.DOWN)
                .longValueExact();

        long totalTax = nationalTax + localTax;

        BigDecimal baseBd = BigDecimal.valueOf(taxableBase);
        BigDecimal nationalEffective = BigDecimal.valueOf(nationalTax)
                .divide(baseBd, RATE_SCALE, RoundingMode.HALF_UP);
        BigDecimal totalEffective = BigDecimal.valueOf(totalTax)
                .divide(baseBd, RATE_SCALE, RoundingMode.HALF_UP);

        return new IncomeTaxReport(
                taxableBase,
                nationalTax,
                localTax,
                totalTax,
                appliedBracket.rate(),
                totalEffective,
                nationalEffective,
                appliedIndex,
                breakdown);
    }
}
