package com.msp.fin.ledger;

import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class DoubleEntryLedgerTest {

    @Test
    void postsMultiLineCommerceSaleAndComputesBalances() {
        DoubleEntryLedger ledger = new DoubleEntryLedger();
        ledger.registerAccount(new Account("1010", "Cash", AccountType.ASSET, "KRW"));
        ledger.registerAccount(new Account("4010", "Sales Revenue", AccountType.REVENUE, "KRW"));
        ledger.registerAccount(new Account("2110", "VAT Payable", AccountType.LIABILITY, "KRW"));

        JournalEntry sale = new JournalEntry(
                "JE-001",
                Instant.parse("2026-01-15T10:00:00Z"),
                "Order #1001 payment with 10% VAT",
                "KRW",
                List.of(
                        Posting.debit("1010", 11000),
                        Posting.credit("4010", 10000),
                        Posting.credit("2110", 1000)
                ));
        ledger.post(sale);

        assertEquals(0, new BigDecimal("11000").compareTo(ledger.getBalance("1010")));
        assertEquals(0, new BigDecimal("10000").compareTo(ledger.getBalance("4010")));
        assertEquals(0, new BigDecimal("1000").compareTo(ledger.getBalance("2110")));
        assertTrue(ledger.verifyAccountingEquation("KRW"));
    }

    @Test
    void verifiesTrialBalanceAcrossAllFiveAccountTypes() {
        DoubleEntryLedger ledger = new DoubleEntryLedger();
        ledger.registerAccount(new Account("1010", "Cash", AccountType.ASSET, "USD"));
        ledger.registerAccount(new Account("2010", "Accounts Payable", AccountType.LIABILITY, "USD"));
        ledger.registerAccount(new Account("3010", "Owner Equity", AccountType.EQUITY, "USD"));
        ledger.registerAccount(new Account("4010", "Subscription Revenue", AccountType.REVENUE, "USD"));
        ledger.registerAccount(new Account("5010", "Cloud Hosting Expense", AccountType.EXPENSE, "USD"));

        Instant now = Instant.parse("2026-02-01T00:00:00Z");
        ledger.post(new JournalEntry("JE-1", now, "Initial capital", "USD", List.of(
                Posting.debit("1010", new BigDecimal("5000.00")),
                Posting.credit("3010", new BigDecimal("5000.00"))
        )));
        ledger.post(new JournalEntry("JE-2", now, "Monthly SaaS sales", "USD", List.of(
                Posting.debit("1010", new BigDecimal("1200.50")),
                Posting.credit("4010", new BigDecimal("1200.50"))
        )));
        ledger.post(new JournalEntry("JE-3", now, "Cloud invoice accrued", "USD", List.of(
                Posting.debit("5010", new BigDecimal("350.25")),
                Posting.credit("2010", new BigDecimal("350.25"))
        )));

        TrialBalance tb = ledger.trialBalance("USD");
        assertTrue(tb.balanced());
        assertEquals(0, new BigDecimal("6550.75").compareTo(tb.totalDebits()));
        assertEquals(0, new BigDecimal("6550.75").compareTo(tb.totalCredits()));
        assertTrue(ledger.verifyAccountingEquation("USD"));
    }

    @Test
    void rejectsUnbalancedJournalEntry() {
        IllegalArgumentException ex = assertThrows(IllegalArgumentException.class, () ->
                new JournalEntry(
                        "JE-BAD",
                        Instant.now(),
                        "Out of balance",
                        "KRW",
                        List.of(
                                Posting.debit("1010", 1000),
                                Posting.credit("4010", 999)
                        )));
        assertTrue(ex.getMessage().contains("Unbalanced"));
    }

    @Test
    void rejectsUnknownAccountAndCurrencyMismatch() {
        DoubleEntryLedger ledger = new DoubleEntryLedger();
        ledger.registerAccount(new Account("1010", "Cash KRW", AccountType.ASSET, "KRW"));
        ledger.registerAccount(new Account("4010", "Revenue USD", AccountType.REVENUE, "USD"));

        JournalEntry unknownAccount = new JournalEntry("JE-UNK", Instant.now(), "Unknown", "KRW", List.of(
                Posting.debit("1010", 500),
                Posting.credit("9999", 500)
        ));
        assertThrows(IllegalArgumentException.class, () -> ledger.post(unknownAccount));

        JournalEntry mismatch = new JournalEntry("JE-CUR", Instant.now(), "Mismatch", "KRW", List.of(
                Posting.debit("1010", 500),
                Posting.credit("4010", 500)
        ));
        assertThrows(IllegalArgumentException.class, () -> ledger.post(mismatch));
    }

    @Test
    void rejectsDuplicateAccountCodeAndDuplicateEntryId() {
        DoubleEntryLedger ledger = new DoubleEntryLedger();
        ledger.registerAccount(new Account("1010", "Cash", AccountType.ASSET, "KRW"));
        ledger.registerAccount(new Account("3010", "Equity", AccountType.EQUITY, "KRW"));

        assertThrows(IllegalArgumentException.class,
                () -> ledger.registerAccount(new Account("1010", "Cash Dup", AccountType.ASSET, "KRW")));

        JournalEntry je = new JournalEntry("JE-DUP", Instant.now(), "Capital", "KRW", List.of(
                Posting.debit("1010", 1000),
                Posting.credit("3010", 1000)
        ));
        ledger.post(je);
        assertThrows(IllegalArgumentException.class, () -> ledger.post(je));
    }

    @Test
    void handlesContraNegativeBalancesInTrialBalance() {
        DoubleEntryLedger ledger = new DoubleEntryLedger();
        ledger.registerAccount(new Account("1010", "Cash", AccountType.ASSET, "KRW"));
        ledger.registerAccount(new Account("4010", "Revenue", AccountType.REVENUE, "KRW"));

        // Refund larger than sales produces negative asset & negative revenue
        ledger.post(new JournalEntry("JE-REFUND", Instant.now(), "Over-refund", "KRW", List.of(
                Posting.debit("4010", 5000),
                Posting.credit("1010", 5000)
        )));

        assertEquals(0, new BigDecimal("-5000").compareTo(ledger.getBalance("1010")));
        assertEquals(0, new BigDecimal("-5000").compareTo(ledger.getBalance("4010")));
        TrialBalance tb = ledger.trialBalance("KRW");
        assertTrue(tb.balanced());
        assertEquals(0, new BigDecimal("5000").compareTo(tb.totalDebits()));
        assertEquals(0, new BigDecimal("5000").compareTo(tb.totalCredits()));
    }

    @Test
    void filtersEntriesByAccountCodeAndRejectsNonPositivePostings() {
        assertThrows(IllegalArgumentException.class, () -> Posting.debit("1010", BigDecimal.ZERO));
        assertThrows(IllegalArgumentException.class, () -> Posting.credit("1010", new BigDecimal("-10")));

        DoubleEntryLedger ledger = new DoubleEntryLedger();
        ledger.registerAccount(new Account("1010", "Cash", AccountType.ASSET, "KRW"));
        ledger.registerAccount(new Account("4010", "Sales", AccountType.REVENUE, "KRW"));
        ledger.registerAccount(new Account("5010", "Fees", AccountType.EXPENSE, "KRW"));

        ledger.post(new JournalEntry("JE-A", Instant.now(), "Sale", "KRW", List.of(
                Posting.debit("1010", 1000), Posting.credit("4010", 1000))));
        ledger.post(new JournalEntry("JE-B", Instant.now(), "Fee", "KRW", List.of(
                Posting.debit("5010", 100), Posting.credit("1010", 100))));

        assertEquals(2, ledger.getEntriesForAccount("1010").size());
        assertEquals(1, ledger.getEntriesForAccount("4010").size());
        assertEquals(1, ledger.getEntriesForAccount("5010").size());
    }
}
