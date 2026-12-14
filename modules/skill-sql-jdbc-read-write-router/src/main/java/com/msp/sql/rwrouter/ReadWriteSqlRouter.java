package com.msp.sql.rwrouter;

import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * Classifies SQL statements to route pure read-only queries ({@code SELECT}, {@code SHOW}, {@code EXPLAIN})
 * to read replicas via round-robin, while routing writes, {@code FOR UPDATE}, hints ({@code /*+ PRIMARY *\/}),
 * and active write transactions to the primary datasource.
 */
public final class ReadWriteSqlRouter {

    public enum TargetRole { PRIMARY, REPLICA }

    public record RouteDecision(TargetRole role, String datasourceName, String reason) {}

    private final String primaryName;
    private final List<String> replicaNames;
    private final AtomicInteger rrCounter = new AtomicInteger();

    public ReadWriteSqlRouter(String primaryName, List<String> replicaNames) {
        this.primaryName = Objects.requireNonNull(primaryName, "primaryName");
        this.replicaNames = List.copyOf(Objects.requireNonNull(replicaNames, "replicaNames"));
    }

    public RouteDecision route(String sql, boolean inTransaction, boolean forcePrimary) {
        Objects.requireNonNull(sql, "sql");
        if (forcePrimary) {
            return new RouteDecision(TargetRole.PRIMARY, primaryName, "forced-primary");
        }
        if (inTransaction) {
            return new RouteDecision(TargetRole.PRIMARY, primaryName, "active-transaction");
        }
        String upper = sql.trim().toUpperCase(Locale.ROOT);
        if (upper.contains("/*+ PRIMARY */") || upper.contains("/*+ MASTER */")) {
            return new RouteDecision(TargetRole.PRIMARY, primaryName, "sql-hint-primary");
        }
        String stripped = stripLeadingComments(upper);
        boolean isRead = stripped.startsWith("SELECT ") || stripped.startsWith("SELECT\n")
                || stripped.startsWith("SHOW ") || stripped.startsWith("EXPLAIN ");
        if (!isRead || stripped.contains(" FOR UPDATE") || stripped.contains(" FOR SHARE")) {
            return new RouteDecision(TargetRole.PRIMARY, primaryName, "write-or-lock-statement");
        }
        if (replicaNames.isEmpty()) {
            return new RouteDecision(TargetRole.PRIMARY, primaryName, "no-replicas-configured");
        }
        int idx = Math.floorMod(rrCounter.getAndIncrement(), replicaNames.size());
        return new RouteDecision(TargetRole.REPLICA, replicaNames.get(idx), "read-only-round-robin");
    }

    private static String stripLeadingComments(String s) {
        int i = 0;
        while (i < s.length()) {
            while (i < s.length() && Character.isWhitespace(s.charAt(i))) i++;
            if (s.startsWith("/*", i)) {
                int end = s.indexOf("*/", i + 2);
                if (end < 0) break;
                i = end + 2;
            } else if (s.startsWith("--", i)) {
                int end = s.indexOf('\n', i + 2);
                if (end < 0) return "";
                i = end + 1;
            } else {
                break;
            }
        }
        return s.substring(i);
    }
}
