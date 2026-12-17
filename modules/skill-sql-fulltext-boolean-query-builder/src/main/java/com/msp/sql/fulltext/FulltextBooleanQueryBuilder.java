package com.msp.sql.fulltext;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/**
 * Pure Java Full-Text Boolean Query builder translating safe structured terms
 * (must, should, mustNot, prefix) into PostgreSQL {@code tsquery}, MySQL {@code IN BOOLEAN MODE},
 * and SQLite {@code FTS5 MATCH} expressions.
 */
public final class FulltextBooleanQueryBuilder {

    public enum Engine { POSTGRES_TSQUERY, MYSQL_BOOLEAN, SQLITE_FTS5 }

    private final List<String> must = new ArrayList<>();
    private final List<String> mustNot = new ArrayList<>();
    private final List<String> prefix = new ArrayList<>();

    public FulltextBooleanQueryBuilder must(String term) {
        must.add(sanitize(term));
        return this;
    }

    public FulltextBooleanQueryBuilder mustNot(String term) {
        mustNot.add(sanitize(term));
        return this;
    }

    public FulltextBooleanQueryBuilder prefix(String termPrefix) {
        prefix.add(sanitize(termPrefix));
        return this;
    }

    public String build(Engine engine) {
        Objects.requireNonNull(engine, "engine");
        if (must.isEmpty() && prefix.isEmpty() && mustNot.isEmpty()) {
            throw new IllegalStateException("At least one search term is required");
        }
        return switch (engine) {
            case POSTGRES_TSQUERY -> buildPostgres();
            case MYSQL_BOOLEAN -> buildMysql();
            case SQLITE_FTS5 -> buildSqliteFts5();
        };
    }

    private String buildPostgres() {
        List<String> parts = new ArrayList<>();
        for (String t : must) parts.add(t);
        for (String p : prefix) parts.add(p + ":*");
        for (String n : mustNot) parts.add("!" + n);
        return String.join(" & ", parts);
    }

    private String buildMysql() {
        List<String> parts = new ArrayList<>();
        for (String t : must) parts.add("+" + t);
        for (String p : prefix) parts.add("+" + p + "*");
        for (String n : mustNot) parts.add("-" + n);
        return String.join(" ", parts);
    }

    private String buildSqliteFts5() {
        List<String> pos = new ArrayList<>();
        for (String t : must) pos.add(t);
        for (String p : prefix) pos.add(p + "*");
        String base = String.join(" AND ", pos);
        if (mustNot.isEmpty()) {
            return base;
        }
        StringBuilder sb = new StringBuilder(base);
        for (String n : mustNot) {
            if (!sb.isEmpty()) sb.append(" ");
            sb.append("NOT ").append(n);
        }
        return sb.toString();
    }

    private static String sanitize(String raw) {
        if (raw == null || raw.isBlank()) {
            throw new IllegalArgumentException("term must not be blank");
        }
        String cleaned = raw.trim().replaceAll("[^\\p{L}\\p{N}_-]", "");
        if (cleaned.isEmpty()) {
            throw new IllegalArgumentException("term contains no searchable characters: " + raw);
        }
        return cleaned;
    }
}
