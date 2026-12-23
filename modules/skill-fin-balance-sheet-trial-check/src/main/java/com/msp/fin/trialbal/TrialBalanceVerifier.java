package com.msp.fin.trialbal;

import java.math.BigDecimal;
import java.util.List;
import java.util.Objects;

/**
 * Pure Java 21 accounting trial balance debit/credit equilibrium verifier.
 */
public final class TrialBalanceVerifier {

    public record AccountLine(String accountCode, String accountName, BigDecimal debit, BigDecimal credit) {
        public AccountLine {
            Objects.requireNonNull(accountCode, "accountCode must not be null");
            Objects.requireNonNull(debit, "debit must not be null");
            Objects.requireNonNull(credit, "credit must not be null");
            if (debit.signum() < 0 || credit.signum() < 0) {
                throw new IllegalArgumentException("Debit and credit must be non-negative");
            }
        }
    }

    public record TrialBalanceReport(
            BigDecimal totalDebits,
            BigDecimal totalCredits,
            BigDecimal discrepancy,
            boolean balanced,
            int accountCount) {
    }

    private TrialBalanceVerifier() {
    }

    public static TrialBalanceReport verify(List<AccountLine> lines) {
        Objects.requireNonNull(lines, "lines must not be null");
        BigDecimal debits = BigDecimal.ZERO;
        BigDecimal credits = BigDecimal.ZERO;
        for (AccountLine line : lines) {
            debits = debits.add(line.debit());
            credits = credits.add(line.credit());
        }
        BigDecimal diff = debits.subtract(credits);
        return new TrialBalanceReport(debits, credits, diff, diff.compareTo(BigDecimal.ZERO) == 0, lines.size());
    }
}
