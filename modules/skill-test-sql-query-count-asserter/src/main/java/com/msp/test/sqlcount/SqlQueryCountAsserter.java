package com.msp.test.sqlcount;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Pure Java SQL Query Count &amp; N+1 Regression Asserter.
 * Records executed SQL statements, classifies them by DML verb, and enforces per-verb and total query budgets.
 */
public final class SqlQueryCountAsserter {

    public enum Verb { SELECT, INSERT, UPDATE, DELETE, OTHER }

    private final List<String> recordedSql = new ArrayList<>();
    private final Map<Verb, Integer> counts = new EnumMap<>(Verb.class);

    public SqlQueryCountAsserter() {
        for (Verb v : Verb.values()) counts.put(v, 0);
    }

    public synchronized void record(String sql) {
        if (sql == null || sql.isBlank()) return;
        recordedSql.add(sql);
        counts.merge(classify(sql), 1, Integer::sum);
    }

    public synchronized int totalCount() {
        return recordedSql.size();
    }

    public synchronized int countOf(Verb verb) {
        return counts.getOrDefault(verb, 0);
    }

    public synchronized void assertMaxTotal(int maxTotal) {
        if (totalCount() > maxTotal) {
            throw new AssertionError("Expected at most " + maxTotal + " SQL queries, but executed " + totalCount());
        }
    }

    public synchronized void assertMaxSelects(int maxSelects) {
        int actual = countOf(Verb.SELECT);
        if (actual > maxSelects) {
            throw new AssertionError("Possible N+1 regression: expected <= " + maxSelects
                    + " SELECT queries, but executed " + actual);
        }
    }

    public synchronized void reset() {
        recordedSql.clear();
        for (Verb v : Verb.values()) counts.put(v, 0);
    }

    public static Verb classify(String sql) {
        String trimmed = sql.trim().toUpperCase(Locale.ROOT);
        if (trimmed.startsWith("SELECT") || trimmed.startsWith("WITH")) return Verb.SELECT;
        if (trimmed.startsWith("INSERT")) return Verb.INSERT;
        if (trimmed.startsWith("UPDATE")) return Verb.UPDATE;
        if (trimmed.startsWith("DELETE")) return Verb.DELETE;
        return Verb.OTHER;
    }
}
