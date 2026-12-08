package com.msp.fin.ledger;

import java.math.BigDecimal;
import java.util.Objects;

/**
 * Single debit or credit line within a {@link JournalEntry}.
 */
public record Posting(String accountCode, PostingSide side, BigDecimal amount) {

    public Posting {
        if (accountCode == null || accountCode.isBlank()) {
            throw new IllegalArgumentException("Account code must not be blank");
        }
        Objects.requireNonNull(side, "Posting side must not be null");
        Objects.requireNonNull(amount, "Posting amount must not be null");
        if (amount.compareTo(BigDecimal.ZERO) <= 0) {
            throw new IllegalArgumentException("Posting amount must be strictly positive: " + amount);
        }
        accountCode = accountCode.trim();
    }

    public static Posting debit(String accountCode, BigDecimal amount) {
        return new Posting(accountCode, PostingSide.DEBIT, amount);
    }

    public static Posting debit(String accountCode, long amount) {
        return new Posting(accountCode, PostingSide.DEBIT, BigDecimal.valueOf(amount));
    }

    public static Posting credit(String accountCode, BigDecimal amount) {
        return new Posting(accountCode, PostingSide.CREDIT, amount);
    }

    public static Posting credit(String accountCode, long amount) {
        return new Posting(accountCode, PostingSide.CREDIT, BigDecimal.valueOf(amount));
    }
}
