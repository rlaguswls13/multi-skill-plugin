package com.msp.fin.ledger;

import java.util.Objects;

/**
 * Immutable chart-of-accounts definition.
 */
public record Account(String code, String name, AccountType type, String currency) {

    public Account {
        if (code == null || code.isBlank()) {
            throw new IllegalArgumentException("Account code must not be blank");
        }
        if (name == null || name.isBlank()) {
            throw new IllegalArgumentException("Account name must not be blank");
        }
        Objects.requireNonNull(type, "Account type must not be null");
        if (currency == null || currency.isBlank()) {
            throw new IllegalArgumentException("Currency must not be blank");
        }
        code = code.trim();
        name = name.trim();
        currency = currency.trim().toUpperCase();
    }
}
