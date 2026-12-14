package com.msp.fin.reconcile3way;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

/**
 * 3-Way settlement reconciler matching internal Order Ledger, PG Transactions, and Bank Statements (Pure Java 21).
 */
public final class ThreeWaySettlementReconciler {

    public enum DiscrepancyType {
        AMOUNT_MISMATCH, MISSING_IN_ORDER, MISSING_IN_PG, MISSING_IN_BANK
    }

    public record Discrepancy(String txId, DiscrepancyType type, Long orderAmount, Long pgAmount, Long bankAmount) {
    }

    public record ReconciliationReport(List<String> matchedTxIds, List<Discrepancy> discrepancies,
                                       long totalMatchedAmount) {
        public boolean isClean() {
            return discrepancies.isEmpty();
        }
    }

    private ThreeWaySettlementReconciler() {
    }

    public static ReconciliationReport reconcile(Map<String, Long> orderLedger,
                                                 Map<String, Long> pgTransactions,
                                                 Map<String, Long> bankStatements) {
        Objects.requireNonNull(orderLedger, "orderLedger");
        Objects.requireNonNull(pgTransactions, "pgTransactions");
        Objects.requireNonNull(bankStatements, "bankStatements");

        Set<String> allIds = new LinkedHashSet<>();
        allIds.addAll(orderLedger.keySet());
        allIds.addAll(pgTransactions.keySet());
        allIds.addAll(bankStatements.keySet());

        List<String> matched = new ArrayList<>();
        List<Discrepancy> discrepancies = new ArrayList<>();
        long matchedTotal = 0;

        for (String id : allIds) {
            Long o = orderLedger.get(id);
            Long p = pgTransactions.get(id);
            Long b = bankStatements.get(id);

            boolean missing = false;
            if (o == null) { discrepancies.add(new Discrepancy(id, DiscrepancyType.MISSING_IN_ORDER, null, p, b)); missing = true; }
            if (p == null) { discrepancies.add(new Discrepancy(id, DiscrepancyType.MISSING_IN_PG, o, null, b)); missing = true; }
            if (b == null) { discrepancies.add(new Discrepancy(id, DiscrepancyType.MISSING_IN_BANK, o, p, null)); missing = true; }
            if (missing) continue;

            if (o.equals(p) && p.equals(b)) {
                matched.add(id);
                matchedTotal += o;
            } else {
                discrepancies.add(new Discrepancy(id, DiscrepancyType.AMOUNT_MISMATCH, o, p, b));
            }
        }
        return new ReconciliationReport(List.copyOf(matched), List.copyOf(discrepancies), matchedTotal);
    }

    public static Map<String, Long> ofEntries(Object... kvPairs) {
        Map<String, Long> m = new LinkedHashMap<>();
        for (int i = 0; i + 1 < kvPairs.length; i += 2) {
            m.put((String) kvPairs[i], ((Number) kvPairs[i + 1]).longValue());
        }
        return m;
    }
}
