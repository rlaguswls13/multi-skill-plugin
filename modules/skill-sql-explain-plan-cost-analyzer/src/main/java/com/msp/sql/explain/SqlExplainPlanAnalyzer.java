package com.msp.sql.explain;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Pure Java 21 execution plan analyzer for PostgreSQL {@code EXPLAIN [ANALYZE]} text
 * and MySQL tabular ({@code | ... |}) or vertical ({@code \G}) {@code EXPLAIN} output.
 */
public final class SqlExplainPlanAnalyzer {

    // PostgreSQL node line: optional indent + "-> " + Operation [on table] + (cost=0.00..123.45 rows=100 width=16) [optional (actual time=... rows=5000 loops=1)]
    private static final Pattern PG_NODE_LINE = Pattern.compile(
            "^\\s*(?:->\\s*)?([A-Za-z0-9_ ]+?)\\s*\\(cost=([0-9.]+)\\.\\.([0-9.]+)\\s+rows=([0-9]+)\\s+width=[0-9]+\\)(.*)$"
    );
    private static final Pattern PG_ACTUAL_ROWS = Pattern.compile(
            "actual\\s+time=[0-9.]+\\.\\.[0-9.]+\\s+rows=([0-9]+)"
    );
    private static final Pattern PG_RELATION = Pattern.compile(
            "\\bon\\s+([A-Za-z0-9_.\"]+)"
    );
    private static final Pattern PG_SORT_DISK = Pattern.compile(
            "Sort Method:\\s*external\\s+(?:merge|sort)\\s+Disk", Pattern.CASE_INSENSITIVE
    );

    private SqlExplainPlanAnalyzer() {
    }

    /**
     * Auto-detects the dialect (PostgreSQL vs MySQL) and analyzes the EXPLAIN text using default thresholds.
     */
    public static ExplainAnalysisReport analyze(String explainText) {
        return analyze(explainText, PlanDialect.AUTO, ExplainAnalyzerThresholds.defaults());
    }

    /**
     * Analyzes the EXPLAIN text using the specified dialect and default thresholds.
     */
    public static ExplainAnalysisReport analyze(String explainText, PlanDialect dialect) {
        return analyze(explainText, dialect, ExplainAnalyzerThresholds.defaults());
    }

    /**
     * Analyzes the EXPLAIN text using the specified dialect and custom thresholds.
     */
    public static ExplainAnalysisReport analyze(
            String explainText,
            PlanDialect dialect,
            ExplainAnalyzerThresholds thresholds
    ) {
        if (explainText == null || explainText.isBlank()) {
            throw new IllegalArgumentException("explainText must not be blank");
        }
        Objects.requireNonNull(dialect, "dialect must not be null");
        Objects.requireNonNull(thresholds, "thresholds must not be null");

        PlanDialect resolved = dialect == PlanDialect.AUTO ? detectDialect(explainText) : dialect;
        return resolved == PlanDialect.POSTGRES
                ? analyzePostgres(explainText, thresholds)
                : analyzeMysql(explainText, thresholds);
    }

    private static PlanDialect detectDialect(String text) {
        if (text.contains("(cost=") || text.contains("Seq Scan") || text.contains("Index Scan")) {
            return PlanDialect.POSTGRES;
        }
        if (text.contains("select_type") || text.contains("possible_keys") || text.contains("Extra")) {
            return PlanDialect.MYSQL;
        }
        throw new IllegalArgumentException(
                "Unable to auto-detect EXPLAIN dialect; specify PlanDialect.POSTGRES or PlanDialect.MYSQL explicitly");
    }

    private static ExplainAnalysisReport analyzePostgres(String text, ExplainAnalyzerThresholds thresholds) {
        List<PlanNode> nodes = new ArrayList<>();
        List<PlanFinding> findings = new ArrayList<>();
        double maxCost = 0.0;
        long maxRows = 0L;

        String[] lines = text.split("\\r?\\n");
        for (String line : lines) {
            if (PG_SORT_DISK.matcher(line).find()) {
                findings.add(new PlanFinding(
                        Severity.CRITICAL,
                        FindingCode.EXTERNAL_SORT_SPILL,
                        "Sort",
                        "PostgreSQL sort spilled to disk: " + line.trim(),
                        "Add an index matching the ORDER BY clause or increase work_mem for this session."
                ));
                continue;
            }

            Matcher m = PG_NODE_LINE.matcher(line);
            if (!m.find()) {
                continue;
            }

            String header = m.group(1).trim();
            double startupCost = Double.parseDouble(m.group(2));
            double totalCost = Double.parseDouble(m.group(3));
            long estRows = Long.parseLong(m.group(4));
            String tail = m.group(5) == null ? "" : m.group(5).trim();

            Long actualRows = null;
            Matcher actualMatcher = PG_ACTUAL_ROWS.matcher(tail);
            if (actualMatcher.find()) {
                actualRows = Long.parseLong(actualMatcher.group(1));
            }

            String relation = "";
            Matcher relMatcher = PG_RELATION.matcher(header);
            if (relMatcher.find()) {
                relation = relMatcher.group(1).replace("\"", "");
            }

            String operation = header.contains(" on ")
                    ? header.substring(0, header.indexOf(" on ")).trim()
                    : header;

            PlanNode node = new PlanNode(operation, relation, startupCost, totalCost, estRows, actualRows, operation, tail);
            nodes.add(node);

            if (totalCost > maxCost) {
                maxCost = totalCost;
            }
            if (estRows > maxRows) {
                maxRows = estRows;
            }

            String target = relation.isEmpty() ? operation : relation;
            String opLower = operation.toLowerCase(Locale.ROOT);

            if (opLower.contains("seq scan")) {
                Severity sev = estRows >= thresholds.highRowsThreshold() || totalCost >= thresholds.highCostThreshold()
                        ? Severity.CRITICAL
                        : Severity.WARNING;
                findings.add(new PlanFinding(
                        sev,
                        FindingCode.FULL_TABLE_SCAN,
                        target,
                        "Sequential scan (Seq Scan) on '" + target + "' (cost=" + totalCost + ", rows=" + estRows + ").",
                        "Create a selective B-Tree index on the WHERE/JOIN filter columns of '" + target + "'."
                ));
            }

            if (totalCost >= thresholds.highCostThreshold()) {
                findings.add(new PlanFinding(
                        Severity.WARNING,
                        FindingCode.HIGH_COST,
                        target,
                        "Operator '" + operation + "' has high estimated total cost: " + totalCost + ".",
                        "Review predicates, join order, and index selectivity on '" + target + "'."
                ));
            }

            if (estRows >= thresholds.highRowsThreshold()) {
                findings.add(new PlanFinding(
                        Severity.WARNING,
                        FindingCode.HIGH_ROWS_SCANNED,
                        target,
                        "Operator '" + operation + "' estimates scanning " + estRows + " rows.",
                        "Tighten filter predicates, paginate with keyset seek, or add a composite index."
                ));
            }

            if (actualRows != null && estRows > 0) {
                double ratio = actualRows > estRows
                        ? (double) actualRows / (double) estRows
                        : (double) estRows / Math.max(1.0, (double) actualRows);
                if (ratio >= thresholds.rowDriftRatioThreshold()) {
                    findings.add(new PlanFinding(
                            Severity.WARNING,
                            FindingCode.ROW_ESTIMATE_DRIFT,
                            target,
                            "Row estimate drift on '" + target + "': estimated=" + estRows + ", actual=" + actualRows + ".",
                            "Run ANALYZE on '" + target + "' or create extended statistics (CREATE STATISTICS) for correlated columns."
                    ));
                }
            }
        }

        if (nodes.isEmpty()) {
            throw new IllegalArgumentException("No PostgreSQL EXPLAIN plan nodes could be parsed from input");
        }

        return new ExplainAnalysisReport(PlanDialect.POSTGRES, nodes, findings, maxCost, maxRows);
    }

    private static ExplainAnalysisReport analyzeMysql(String text, ExplainAnalyzerThresholds thresholds) {
        List<Map<String, String>> rows = text.contains("|")
                ? parseMysqlTabular(text)
                : parseMysqlVertical(text);

        if (rows.isEmpty()) {
            throw new IllegalArgumentException("No MySQL EXPLAIN rows could be parsed from input");
        }

        List<PlanNode> nodes = new ArrayList<>();
        List<PlanFinding> findings = new ArrayList<>();
        long maxRows = 0L;

        for (Map<String, String> row : rows) {
            String table = row.getOrDefault("table", "");
            String accessType = row.getOrDefault("type", "");
            String key = row.getOrDefault("key", "");
            String extra = row.getOrDefault("extra", "");
            Long estRows = parseLongOrNull(row.get("rows"));

            if (estRows != null && estRows > maxRows) {
                maxRows = estRows;
            }

            PlanNode node = new PlanNode(
                    row.getOrDefault("select_type", "SIMPLE"),
                    table,
                    null,
                    null,
                    estRows,
                    null,
                    accessType,
                    extra
            );
            nodes.add(node);

            String target = table.isEmpty() ? "<derived>" : table;
            String typeLower = accessType.toLowerCase(Locale.ROOT);
            String extraLower = extra.toLowerCase(Locale.ROOT);

            if ("all".equals(typeLower)) {
                findings.add(new PlanFinding(
                        Severity.CRITICAL,
                        FindingCode.FULL_TABLE_SCAN,
                        target,
                        "MySQL full table scan (type=ALL) on '" + target + "'"
                                + (estRows != null ? " (rows=" + estRows + ")" : "") + ".",
                        "Add a B-Tree index covering the WHERE/JOIN columns on '" + target + "'."
                ));
            } else if ("index".equals(typeLower)) {
                findings.add(new PlanFinding(
                        Severity.WARNING,
                        FindingCode.FULL_INDEX_SCAN,
                        target,
                        "MySQL full index scan (type=index) on '" + target + "'.",
                        "Verify leading index columns match WHERE predicates to turn full index scan into range/ref."
                ));
            }

            if ((key.isEmpty() || "null".equalsIgnoreCase(key)) && !"all".equals(typeLower)) {
                findings.add(new PlanFinding(
                        Severity.WARNING,
                        FindingCode.NO_INDEX_USED,
                        target,
                        "No index chosen (key=NULL) for table '" + target + "'.",
                        "Check for non-sargable expressions (e.g. functions on indexed columns) or implicit type casts."
                ));
            }

            if (extraLower.contains("using filesort")) {
                findings.add(new PlanFinding(
                        Severity.WARNING,
                        FindingCode.FILESORT,
                        target,
                        "MySQL 'Using filesort' detected on '" + target + "'.",
                        "Align composite index trailing columns with ORDER BY direction (ESR rule)."
                ));
            }

            if (extraLower.contains("using temporary")) {
                findings.add(new PlanFinding(
                        Severity.WARNING,
                        FindingCode.TEMPORARY_TABLE,
                        target,
                        "MySQL 'Using temporary' detected on '" + target + "'.",
                        "Add an index matching GROUP BY / DISTINCT columns to avoid internal temporary table creation."
                ));
            }

            if (estRows != null && estRows >= thresholds.highRowsThreshold()) {
                findings.add(new PlanFinding(
                        Severity.WARNING,
                        FindingCode.HIGH_ROWS_SCANNED,
                        target,
                        "High estimated rows scanned on '" + target + "': " + estRows + ".",
                        "Narrow filter selectivity, add a covering index, or use keyset pagination."
                ));
            }
        }

        return new ExplainAnalysisReport(PlanDialect.MYSQL, nodes, findings, 0.0, maxRows);
    }

    private static List<Map<String, String>> parseMysqlTabular(String text) {
        List<Map<String, String>> result = new ArrayList<>();
        List<String> headers = null;

        for (String rawLine : text.split("\\r?\\n")) {
            String line = rawLine.trim();
            if (!line.startsWith("|") || !line.endsWith("|")) {
                continue;
            }
            String inner = line.substring(1, line.length() - 1);
            String[] cells = inner.split("\\|", -1);
            List<String> trimmed = new ArrayList<>(cells.length);
            for (String cell : cells) {
                trimmed.add(cell.trim());
            }

            if (headers == null) {
                headers = new ArrayList<>(trimmed.size());
                for (String h : trimmed) {
                    headers.add(h.toLowerCase(Locale.ROOT));
                }
                continue;
            }

            Map<String, String> row = new LinkedHashMap<>();
            for (int i = 0; i < Math.min(headers.size(), trimmed.size()); i++) {
                row.put(headers.get(i), trimmed.get(i));
            }
            result.add(row);
        }
        return result;
    }

    private static List<Map<String, String>> parseMysqlVertical(String text) {
        List<Map<String, String>> result = new ArrayList<>();
        Map<String, String> current = null;

        for (String rawLine : text.split("\\r?\\n")) {
            String line = rawLine.trim();
            if (line.isEmpty()) {
                continue;
            }
            if (line.startsWith("***") && line.endsWith("***")) {
                if (current != null && !current.isEmpty()) {
                    result.add(current);
                }
                current = new LinkedHashMap<>();
                continue;
            }
            int colon = line.indexOf(':');
            if (colon > 0) {
                if (current == null) {
                    current = new LinkedHashMap<>();
                }
                String key = line.substring(0, colon).trim().toLowerCase(Locale.ROOT);
                String value = line.substring(colon + 1).trim();
                current.put(key, value);
            }
        }
        if (current != null && !current.isEmpty()) {
            result.add(current);
        }
        return result;
    }

    private static Long parseLongOrNull(String value) {
        if (value == null || value.isBlank() || "null".equalsIgnoreCase(value.trim())) {
            return null;
        }
        try {
            return Long.parseLong(value.trim());
        } catch (NumberFormatException ex) {
            return null;
        }
    }
}
