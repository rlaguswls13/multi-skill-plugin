package com.msp.fin.amortization;

import java.math.BigDecimal;
import java.math.MathContext;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/**
 * Pure Java 21 {@link BigDecimal} loan amortization schedule generator supporting
 * {@link RepaymentMethod#EQUAL_INSTALLMENT} (원리금균등),
 * {@link RepaymentMethod#EQUAL_PRINCIPAL} (원금균등), and
 * {@link RepaymentMethod#BULLET} (만기일시).
 *
 * <p>Applies exact final-installment penny adjustment so that the final period's
 * {@code endingBalance} is always exactly zero and {@code sum(principalPayment) == principal}.
 */
public final class LoanAmortizationCalculator {

    private static final MathContext MC = MathContext.DECIMAL128;
    private static final BigDecimal TWELVE = BigDecimal.valueOf(12);

    private LoanAmortizationCalculator() {
    }

    /**
     * Generates a complete amortization schedule with {@link RoundingMode#HALF_UP} and no payment dates.
     */
    public static AmortizationSchedule generate(
            BigDecimal principal,
            BigDecimal annualInterestRate,
            int termMonths,
            RepaymentMethod method,
            int scale
    ) {
        return generate(principal, annualInterestRate, termMonths, method, scale, RoundingMode.HALF_UP, null);
    }

    /**
     * Generates a complete amortization schedule with explicit rounding mode and optional first payment date.
     */
    public static AmortizationSchedule generate(
            BigDecimal principal,
            BigDecimal annualInterestRate,
            int termMonths,
            RepaymentMethod method,
            int scale,
            RoundingMode roundingMode,
            LocalDate firstPaymentDate
    ) {
        Objects.requireNonNull(principal, "principal must not be null");
        Objects.requireNonNull(annualInterestRate, "annualInterestRate must not be null");
        Objects.requireNonNull(method, "method must not be null");
        Objects.requireNonNull(roundingMode, "roundingMode must not be null");
        if (principal.compareTo(BigDecimal.ZERO) <= 0) {
            throw new IllegalArgumentException("principal must be > 0");
        }
        if (annualInterestRate.compareTo(BigDecimal.ZERO) < 0) {
            throw new IllegalArgumentException("annualInterestRate must be >= 0");
        }
        if (termMonths <= 0) {
            throw new IllegalArgumentException("termMonths must be > 0");
        }
        if (scale < 0) {
            throw new IllegalArgumentException("scale must be >= 0");
        }

        BigDecimal scaledPrincipal = principal.setScale(scale, roundingMode);
        BigDecimal monthlyRate = annualInterestRate.divide(TWELVE, MC);
        BigDecimal zero = BigDecimal.ZERO.setScale(scale, roundingMode);

        BigDecimal fixedInstallment = null;
        BigDecimal fixedPrincipal = null;
        if (method == RepaymentMethod.EQUAL_INSTALLMENT) {
            fixedInstallment = computeFixedInstallment(scaledPrincipal, monthlyRate, termMonths, scale, roundingMode);
        } else if (method == RepaymentMethod.EQUAL_PRINCIPAL) {
            fixedPrincipal = scaledPrincipal.divide(BigDecimal.valueOf(termMonths), scale, roundingMode);
        }

        List<AmortizationInstallment> installments = new ArrayList<>(termMonths);
        BigDecimal remaining = scaledPrincipal;
        BigDecimal totalPayment = zero;
        BigDecimal totalPrincipal = zero;
        BigDecimal totalInterest = zero;

        for (int period = 1; period <= termMonths; period++) {
            boolean isFinal = (period == termMonths);
            LocalDate paymentDate = firstPaymentDate == null ? null : firstPaymentDate.plusMonths(period - 1L);
            BigDecimal beginningBalance = remaining;
            BigDecimal interestPayment = beginningBalance.multiply(monthlyRate, MC).setScale(scale, roundingMode);

            BigDecimal principalPayment;
            BigDecimal scheduledPayment;
            if (isFinal) {
                // Final-installment penny adjustment: pay off exact remaining principal so endingBalance == 0
                principalPayment = beginningBalance;
                scheduledPayment = principalPayment.add(interestPayment);
            } else {
                switch (method) {
                    case EQUAL_INSTALLMENT -> {
                        BigDecimal rawPrincipal = fixedInstallment.subtract(interestPayment);
                        if (rawPrincipal.compareTo(BigDecimal.ZERO) < 0) {
                            rawPrincipal = zero;
                        } else if (rawPrincipal.compareTo(beginningBalance) > 0) {
                            rawPrincipal = beginningBalance;
                        }
                        principalPayment = rawPrincipal;
                        scheduledPayment = principalPayment.add(interestPayment);
                    }
                    case EQUAL_PRINCIPAL -> {
                        principalPayment = fixedPrincipal.compareTo(beginningBalance) > 0
                                ? beginningBalance
                                : fixedPrincipal;
                        scheduledPayment = principalPayment.add(interestPayment);
                    }
                    case BULLET -> {
                        principalPayment = zero;
                        scheduledPayment = interestPayment;
                    }
                    default -> throw new IllegalStateException("Unsupported RepaymentMethod: " + method);
                }
            }

            BigDecimal endingBalance = beginningBalance.subtract(principalPayment).setScale(scale, roundingMode);
            installments.add(new AmortizationInstallment(
                    period,
                    paymentDate,
                    beginningBalance,
                    scheduledPayment,
                    principalPayment,
                    interestPayment,
                    endingBalance
            ));

            remaining = endingBalance;
            totalPayment = totalPayment.add(scheduledPayment);
            totalPrincipal = totalPrincipal.add(principalPayment);
            totalInterest = totalInterest.add(interestPayment);
        }

        return new AmortizationSchedule(
                scaledPrincipal,
                annualInterestRate,
                termMonths,
                method,
                scale,
                installments,
                totalPayment,
                totalPrincipal,
                totalInterest
        );
    }

    private static BigDecimal computeFixedInstallment(
            BigDecimal principal,
            BigDecimal monthlyRate,
            int termMonths,
            int scale,
            RoundingMode roundingMode
    ) {
        if (monthlyRate.compareTo(BigDecimal.ZERO) == 0) {
            return principal.divide(BigDecimal.valueOf(termMonths), scale, roundingMode);
        }
        // PMT = P * r * (1 + r)^n / ((1 + r)^n - 1)
        BigDecimal onePlusR = BigDecimal.ONE.add(monthlyRate, MC);
        BigDecimal factor = onePlusR.pow(termMonths, MC);
        BigDecimal numerator = principal.multiply(monthlyRate, MC).multiply(factor, MC);
        BigDecimal denominator = factor.subtract(BigDecimal.ONE, MC);
        return numerator.divide(denominator, scale, roundingMode);
    }
}
