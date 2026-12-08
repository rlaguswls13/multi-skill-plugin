package com.msp.fin.ledger;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Objects;

/**
 * Balanced double-entry journal transaction enforcing {@code sum(debits) == sum(credits)}.
 */
public record JournalEntry(
        String entryId,
        Instant postedAt,
        String description,
        String currency,
        List<Posting> postings
) {

    public JournalEntry {
        if (entryId == null || entryId.isBlank()) {
            throw new IllegalArgumentException("Entry ID must not be blank");
        }
        Objects.requireNonNull(postedAt, "postedAt must not be null");
        if (currency == null || currency.isBlank()) {
            throw new IllegalArgumentException("Currency must not be blank");
        }
        Objects.requireNonNull(postings, "Postings must not be null");
        if (postings.size() < 2) {
            throw new IllegalArgumentException("JournalEntry requires at least 2 postings");
        }

        entryId = entryId.trim();
        description = description == null ? "" : description.trim();
        currency = currency.trim().toUpperCase();
        postings = List.copyOf(postings);

        BigDecimal debitSum = BigDecimal.ZERO;
        BigDecimal creditSum = BigDecimal.ZERO;
        for (Posting posting : postings) {
            Objects.requireNonNull(posting, "Posting element must not be null");
            if (posting.side() == PostingSide.DEBIT) {
                debitSum = debitSum.add(posting.amount());
            } else {
                creditSum = creditSum.add(posting.amount());
            }
        }
        if (debitSum.compareTo(creditSum) != 0) {
            throw new IllegalArgumentException(
                    "Unbalanced journal entry '" + entryId + "': debits=" + debitSum + ", credits=" + creditSum);
        }
    }

    public BigDecimal totalDebit() {
        return postings.stream()
                .filter(p -> p.side() == PostingSide.DEBIT)
                .map(Posting::amount)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    public BigDecimal totalCredit() {
        return postings.stream()
                .filter(p -> p.side() == PostingSide.CREDIT)
                .map(Posting::amount)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
    }
}
