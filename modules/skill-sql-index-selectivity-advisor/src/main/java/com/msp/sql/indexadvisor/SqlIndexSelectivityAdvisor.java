package com.msp.sql.indexadvisor;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

/**
 * Pure Java 21 composite B-Tree index advisor applying the ESR (Equality -&gt; Sort -&gt; Range)
 * rule combined with column selectivity statistics and covering-index hints.
 */
public final class SqlIndexSelectivityAdvisor {

    private static final int MAX_COVERING_INCLUDE_COLUMNS = 5;
    private static final double DEFAULT_SELECTIVITY = 0.1;

    private SqlIndexSelectivityAdvisor() {
    }

    /**
     * Analyzes a {@link QueryPattern} using optional {@link ColumnStats} to recommend
     * an optimal composite index column order and covering index hints.
     */
    public static IndexRecommendation advise(QueryPattern pattern, List<ColumnStats> columnStats) {
        Objects.requireNonNull(pattern, "pattern must not be null");
        Map<String, ColumnStats> statsMap = new LinkedHashMap<>();
        if (columnStats != null) {
            for (ColumnStats stat : columnStats) {
                if (stat != null) {
                    statsMap.put(stat.column(), stat);
                }
            }
        }
        return advise(pattern, statsMap);
    }

    /**
     * Analyzes a {@link QueryPattern} with a pre-built map of column name -&gt; {@link ColumnStats}.
     */
    public static IndexRecommendation advise(QueryPattern pattern, Map<String, ColumnStats> statsMap) {
        Objects.requireNonNull(pattern, "pattern must not be null");
        Map<String, ColumnStats> safeStats = statsMap == null ? Map.of() : statsMap;

        List<String> rationale = new ArrayList<>();
        List<String> warnings = new ArrayList<>();

        Set<String> eqCols = new LinkedHashSet<>();
        Set<String> inCols = new LinkedHashSet<>();
        Set<String> rangeCols = new LinkedHashSet<>();

        // Join columns behave as equality predicates for nested-loop/index-lookup joins
        for (String joinCol : pattern.joinColumns()) {
            eqCols.add(joinCol);
        }

        for (QueryPredicate predicate : pattern.wherePredicates()) {
            switch (predicate.type()) {
                case EQUALITY, IS_NULL -> eqCols.add(predicate.column());
                case IN_LIST -> {
                    if (!eqCols.contains(predicate.column())) {
                        inCols.add(predicate.column());
                    }
                }
                case RANGE, LIKE_PREFIX -> {
                    if (!eqCols.contains(predicate.column()) && !inCols.contains(predicate.column())) {
                        rangeCols.add(predicate.column());
                    }
                }
                case LIKE_WILDCARD -> warnings.add(
                        "Leading-wildcard LIKE on '" + predicate.column()
                                + "' cannot use a standard B-Tree index; consider a trigram (GIN/GiST) or full-text index."
                );
            }
        }

        // Order equality & IN columns by highest selectivity descending, deterministic tie-break by name
        Comparator<String> bySelectivityDesc = Comparator
                .<String>comparingDouble(col -> selectivityOf(col, safeStats))
                .reversed()
                .thenComparing(Comparator.naturalOrder());

        List<String> sortedEq = new ArrayList<>(eqCols);
        sortedEq.sort(bySelectivityDesc);

        List<String> sortedIn = new ArrayList<>(inCols);
        sortedIn.sort(bySelectivityDesc);

        List<String> sortedRange = new ArrayList<>(rangeCols);
        sortedRange.sort(bySelectivityDesc);

        List<String> keyColumns = new ArrayList<>();
        Set<String> seenKeys = new LinkedHashSet<>();

        // 1. E — Equality & Join columns (most selective first)
        for (String col : sortedEq) {
            if (seenKeys.add(col)) {
                keyColumns.add(col);
                rationale.add("Equality/Join column '" + col + "' placed in leading prefix (selectivity="
                        + formatSelectivity(selectivityOf(col, safeStats)) + ")");
            }
        }

        // 2. IN-list columns (still equality-like, placed after strict equality)
        for (String col : sortedIn) {
            if (seenKeys.add(col)) {
                keyColumns.add(col);
                rationale.add("IN-list column '" + col + "' placed after strict equality columns (selectivity="
                        + formatSelectivity(selectivityOf(col, safeStats)) + ")");
            }
        }

        // 3. S vs R — Sort (GROUP BY / ORDER BY) vs Range
        List<String> sortCandidates = new ArrayList<>();
        for (String g : pattern.groupByColumns()) {
            if (!seenKeys.contains(g) && !sortCandidates.contains(g)) {
                sortCandidates.add(g);
            }
        }
        for (String o : pattern.orderByColumns()) {
            if (!seenKeys.contains(o) && !sortCandidates.contains(o)) {
                sortCandidates.add(o);
            }
        }

        if (!sortCandidates.isEmpty() && !sortedRange.isEmpty()) {
            boolean sortMatchesRange = sortCandidates.size() == 1 && sortedRange.contains(sortCandidates.get(0));
            if (!sortMatchesRange) {
                warnings.add(
                        "Query combines range filter " + sortedRange + " with separate sort columns " + sortCandidates
                                + "; B-Tree index placed sort columns before range (ESR rule) to avoid filesort — verify trade-off with EXPLAIN."
                );
            }
        }

        for (String sortCol : sortCandidates) {
            if (seenKeys.add(sortCol)) {
                keyColumns.add(sortCol);
                rationale.add("Sort/Group column '" + sortCol + "' appended to eliminate external sort (ESR rule)");
            }
        }

        // 4. R — Range / prefix LIKE columns
        if (sortedRange.size() > 1) {
            warnings.add(
                    "Multiple range predicates detected (" + String.join(", ", sortedRange)
                            + "); B-Tree indexes can only narrow one range column effectively per scan."
            );
        }
        for (String rangeCol : sortedRange) {
            if (seenKeys.add(rangeCol)) {
                keyColumns.add(rangeCol);
                rationale.add("Range/prefix column '" + rangeCol + "' placed at trailing position of B-Tree key");
            }
        }

        if (keyColumns.isEmpty()) {
            warnings.add("No indexable WHERE, JOIN, GROUP BY, or ORDER BY columns found for table '"
                    + pattern.tableName() + "'.");
            return new IndexRecommendation(
                    pattern.tableName(),
                    "",
                    List.of(),
                    List.of(),
                    "",
                    false,
                    0.0,
                    rationale,
                    warnings
            );
        }

        // Check low-selectivity single-column index warning
        if (keyColumns.size() == 1 && safeStats.containsKey(keyColumns.get(0))) {
            double sel = selectivityOf(keyColumns.get(0), safeStats);
            if (sel < 0.01) {
                warnings.add("Single-column index on '" + keyColumns.get(0)
                        + "' has very low selectivity (" + formatSelectivity(sel)
                        + "); optimizer may prefer a sequential scan.");
            }
        }

        // 5. Covering index INCLUDE columns for SELECT projections
        List<String> includeColumns = new ArrayList<>();
        boolean covering = false;
        if (!pattern.selectColumns().isEmpty()) {
            List<String> missingFromKey = new ArrayList<>();
            for (String selCol : pattern.selectColumns()) {
                if (!"*".equals(selCol) && !seenKeys.contains(selCol) && !missingFromKey.contains(selCol)) {
                    missingFromKey.add(selCol);
                }
            }
            if (pattern.selectColumns().contains("*")) {
                warnings.add("SELECT * prevents covering index (Index-Only Scan); project only required columns.");
            } else if (missingFromKey.isEmpty()) {
                covering = true;
                rationale.add("All SELECT columns are already covered by the index key (Index-Only Scan eligible).");
            } else if (missingFromKey.size() <= MAX_COVERING_INCLUDE_COLUMNS) {
                includeColumns.addAll(missingFromKey);
                covering = true;
                rationale.add("Added INCLUDE columns " + includeColumns + " to enable Index-Only Scan.");
            } else {
                warnings.add("Too many non-key SELECT columns (" + missingFromKey.size()
                        + ") for a practical covering index INCLUDE list.");
            }
        }

        double combinedSelectivity = estimateCombinedSelectivity(keyColumns, safeStats);
        String indexName = buildIndexName(pattern.tableName(), keyColumns);
        String ddl = buildCreateIndexDdl(pattern.tableName(), indexName, keyColumns, includeColumns);

        return new IndexRecommendation(
                pattern.tableName(),
                indexName,
                keyColumns,
                includeColumns,
                ddl,
                covering,
                combinedSelectivity,
                rationale,
                warnings
        );
    }

    private static double selectivityOf(String column, Map<String, ColumnStats> statsMap) {
        ColumnStats stats = statsMap.get(column);
        return stats == null ? DEFAULT_SELECTIVITY : stats.selectivity();
    }

    private static double estimateCombinedSelectivity(List<String> keyColumns, Map<String, ColumnStats> statsMap) {
        double remainingFraction = 1.0;
        for (String col : keyColumns) {
            double sel = selectivityOf(col, statsMap);
            // Independent attribute heuristic: combined selectivity approaches 1.0 as filters stack
            remainingFraction *= (1.0 - sel);
        }
        return Math.min(1.0, Math.max(0.0, 1.0 - remainingFraction));
    }

    private static String buildIndexName(String tableName, List<String> keyColumns) {
        String joined = String.join("_", keyColumns);
        String raw = "idx_" + tableName + "_" + joined;
        return raw.length() <= 63 ? raw : raw.substring(0, 63);
    }

    private static String buildCreateIndexDdl(
            String tableName,
            String indexName,
            List<String> keyColumns,
            List<String> includeColumns
    ) {
        StringBuilder sb = new StringBuilder();
        sb.append("CREATE INDEX ").append(indexName)
                .append(" ON ").append(tableName)
                .append(" (").append(String.join(", ", keyColumns)).append(')');
        if (!includeColumns.isEmpty()) {
            sb.append(" INCLUDE (").append(String.join(", ", includeColumns)).append(')');
        }
        sb.append(';');
        return sb.toString();
    }

    private static String formatSelectivity(double value) {
        return String.format(java.util.Locale.ROOT, "%.4f", value);
    }
}
