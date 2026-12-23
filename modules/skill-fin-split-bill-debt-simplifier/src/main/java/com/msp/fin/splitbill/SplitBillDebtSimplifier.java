package com.msp.fin.splitbill;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.PriorityQueue;

/**
 * Pure Java 21 group expense debt simplification solver minimizing transfer count.
 */
public final class SplitBillDebtSimplifier {

    public record Transfer(String fromParticipant, String toParticipant, BigDecimal amount) {
    }

    private record Entry(String participant, BigDecimal amount) {
    }

    private SplitBillDebtSimplifier() {
    }

    /**
     * Simplifies net balances (positive = creditor to receive, negative = debtor to pay).
     * Sum of all net balances must equal zero.
     */
    public static List<Transfer> simplify(Map<String, BigDecimal> netBalances) {
        Objects.requireNonNull(netBalances, "netBalances must not be null");
        BigDecimal total = BigDecimal.ZERO;
        Comparator<Entry> desc = Comparator.comparing(Entry::amount).reversed().thenComparing(Entry::participant);
        PriorityQueue<Entry> creditors = new PriorityQueue<>(desc);
        PriorityQueue<Entry> debtors = new PriorityQueue<>(desc);

        for (Map.Entry<String, BigDecimal> e : netBalances.entrySet()) {
            BigDecimal v = e.getValue();
            total = total.add(v);
            if (v.signum() > 0) {
                creditors.add(new Entry(e.getKey(), v));
            } else if (v.signum() < 0) {
                debtors.add(new Entry(e.getKey(), v.negate()));
            }
        }
        if (total.compareTo(BigDecimal.ZERO) != 0) {
            throw new IllegalArgumentException("Net balances must sum to zero, got: " + total);
        }

        List<Transfer> transfers = new ArrayList<>();
        while (!creditors.isEmpty() && !debtors.isEmpty()) {
            Entry c = creditors.poll();
            Entry d = debtors.poll();
            BigDecimal settled = c.amount().min(d.amount());
            transfers.add(new Transfer(d.participant(), c.participant(), settled));
            BigDecimal cRem = c.amount().subtract(settled);
            BigDecimal dRem = d.amount().subtract(settled);
            if (cRem.signum() > 0) creditors.add(new Entry(c.participant(), cRem));
            if (dRem.signum() > 0) debtors.add(new Entry(d.participant(), dRem));
        }
        return List.copyOf(transfers);
    }
}
