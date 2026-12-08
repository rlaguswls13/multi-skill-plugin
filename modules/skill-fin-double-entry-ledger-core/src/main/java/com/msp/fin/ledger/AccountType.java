package com.msp.fin.ledger;

/**
 * Standard five accounting classifications with normal balance side.
 */
public enum AccountType {
    ASSET(true),
    EXPENSE(true),
    LIABILITY(false),
    EQUITY(false),
    REVENUE(false);

    private final boolean debitNormal;

    AccountType(boolean debitNormal) {
        this.debitNormal = debitNormal;
    }

    /**
     * Returns {@code true} if this account type increases with debits (ASSET, EXPENSE),
     * or {@code false} if it increases with credits (LIABILITY, EQUITY, REVENUE).
     */
    public boolean isDebitNormal() {
        return debitNormal;
    }
}
