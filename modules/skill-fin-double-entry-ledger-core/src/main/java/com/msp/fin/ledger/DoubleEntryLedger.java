package com.msp.fin.ledger;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;

/**
 * Thread-safe in-memory double-entry accounting ledger supporting chart of accounts,
 * balanced journal postings, normal-side balance computation, Trial Balance, and
 * accounting equation verification ({@code Assets == Liabilities + Equity + Revenue - Expense}).
 */
public final class DoubleEntryLedger {

    private final Map<String, Account> accounts = new LinkedHashMap<>();
    private final List<JournalEntry> entries = new ArrayList<>();
    private final Set<String> entryIds = new LinkedHashSet<>();

    /**
     * Registers a new account in the chart of accounts.
     */
    public synchronized Account registerAccount(Account account) {
        Objects.requireNonNull(account, "Account must not be null");
        if (accounts.containsKey(account.code())) {
            throw new IllegalArgumentException("Duplicate account code: " + account.code());
        }
        accounts.put(account.code(), account);
        return account;
    }

    /**
     * Looks up an account by code.
     */
    public synchronized Optional<Account> getAccount(String accountCode) {
        if (accountCode == null) {
            return Optional.empty();
        }
        return Optional.ofNullable(accounts.get(accountCode.trim()));
    }

    /**
     * Posts a balanced {@link JournalEntry} after validating account existence, currency match, and uniqueness.
     */
    public synchronized JournalEntry post(JournalEntry entry) {
        Objects.requireNonNull(entry, "JournalEntry must not be null");
        if (entryIds.contains(entry.entryId())) {
            throw new IllegalArgumentException("Duplicate journal entry ID: " + entry.entryId());
        }
        for (Posting posting : entry.postings()) {
            Account account = accounts.get(posting.accountCode());
            if (account == null) {
                throw new IllegalArgumentException("Unknown account code: " + posting.accountCode());
            }
            if (!account.currency().equals(entry.currency())) {
                throw new IllegalArgumentException(
                        "Currency mismatch for account '" + account.code() + "': expected "
                                + account.currency() + ", got " + entry.currency());
            }
        }
        entries.add(entry);
        entryIds.add(entry.entryId());
        return entry;
    }

    /**
     * Computes the net balance of an account according to its {@link AccountType} normal side.
     * For ASSET/EXPENSE: {@code debits - credits}. For LIABILITY/EQUITY/REVENUE: {@code credits - debits}.
     */
    public synchronized BigDecimal getBalance(String accountCode) {
        Account account = accounts.get(accountCode == null ? null : accountCode.trim());
        if (account == null) {
            throw new IllegalArgumentException("Unknown account code: " + accountCode);
        }
        BigDecimal debits = BigDecimal.ZERO;
        BigDecimal credits = BigDecimal.ZERO;
        for (JournalEntry entry : entries) {
            for (Posting posting : entry.postings()) {
                if (posting.accountCode().equals(account.code())) {
                    if (posting.side() == PostingSide.DEBIT) {
                        debits = debits.add(posting.amount());
                    } else {
                        credits = credits.add(posting.amount());
                    }
                }
            }
        }
        return account.type().isDebitNormal() ? debits.subtract(credits) : credits.subtract(debits);
    }

    /**
     * Computes the Trial Balance for all accounts in the given currency.
     */
    public synchronized TrialBalance trialBalance(String currency) {
        if (currency == null || currency.isBlank()) {
            throw new IllegalArgumentException("Currency must not be blank");
        }
        String normalizedCurrency = currency.trim().toUpperCase();
        Map<String, BigDecimal> balances = new LinkedHashMap<>();
        BigDecimal totalDebits = BigDecimal.ZERO;
        BigDecimal totalCredits = BigDecimal.ZERO;

        for (Account account : accounts.values()) {
            if (!account.currency().equals(normalizedCurrency)) {
                continue;
            }
            BigDecimal balance = getBalance(account.code());
            balances.put(account.code(), balance);
            if (account.type().isDebitNormal()) {
                if (balance.compareTo(BigDecimal.ZERO) >= 0) {
                    totalDebits = totalDebits.add(balance);
                } else {
                    totalCredits = totalCredits.add(balance.abs());
                }
            } else {
                if (balance.compareTo(BigDecimal.ZERO) >= 0) {
                    totalCredits = totalCredits.add(balance);
                } else {
                    totalDebits = totalDebits.add(balance.abs());
                }
            }
        }
        boolean balanced = totalDebits.compareTo(totalCredits) == 0;
        return new TrialBalance(normalizedCurrency, balances, totalDebits, totalCredits, balanced);
    }

    /**
     * Verifies the fundamental accounting equation:
     * {@code Assets == Liabilities + Equity + (Revenue - Expense)}.
     */
    public synchronized boolean verifyAccountingEquation(String currency) {
        if (currency == null || currency.isBlank()) {
            throw new IllegalArgumentException("Currency must not be blank");
        }
        String normalizedCurrency = currency.trim().toUpperCase();
        BigDecimal assets = BigDecimal.ZERO;
        BigDecimal liabilities = BigDecimal.ZERO;
        BigDecimal equity = BigDecimal.ZERO;
        BigDecimal revenue = BigDecimal.ZERO;
        BigDecimal expense = BigDecimal.ZERO;

        for (Account account : accounts.values()) {
            if (!account.currency().equals(normalizedCurrency)) {
                continue;
            }
            BigDecimal bal = getBalance(account.code());
            switch (account.type()) {
                case ASSET -> assets = assets.add(bal);
                case LIABILITY -> liabilities = liabilities.add(bal);
                case EQUITY -> equity = equity.add(bal);
                case REVENUE -> revenue = revenue.add(bal);
                case EXPENSE -> expense = expense.add(bal);
            }
        }
        BigDecimal rightSide = liabilities.add(equity).add(revenue).subtract(expense);
        return assets.compareTo(rightSide) == 0;
    }

    public synchronized List<JournalEntry> getEntries() {
        return List.copyOf(entries);
    }

    public synchronized List<JournalEntry> getEntriesForAccount(String accountCode) {
        if (accountCode == null || accountCode.isBlank()) {
            return List.of();
        }
        String code = accountCode.trim();
        return entries.stream()
                .filter(e -> e.postings().stream().anyMatch(p -> p.accountCode().equals(code)))
                .toList();
    }
}
