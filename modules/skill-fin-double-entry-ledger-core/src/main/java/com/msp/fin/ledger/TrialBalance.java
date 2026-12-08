package com.msp.fin.ledger;

import java.math.BigDecimal;
import java.util.Map;
import java.util.Objects;

/**
 * Snapshot of all account balances for a given currency and Trial Balance equality check.
 */
public record TrialBalance(
        String currency,
        Map<String, BigDecimal> accountBalances,
        BigDecimal totalDebits,
        BigDecimal totalCredits,
        boolean balanced
) {

    public TrialBalance {
        Objects.requireNonNull(currency, "currency must not be null");
        Objects.requireNonNull(accountBalances, "accountBalances must not be null");
        Objects.requireNonNull(totalDebits, "totalDebits must not be null");
        Objects.requireNonNull(totalCredits, "totalCredits must not be null");
        accountBalances = Map.copyOf(accountBalances);
    }
}
