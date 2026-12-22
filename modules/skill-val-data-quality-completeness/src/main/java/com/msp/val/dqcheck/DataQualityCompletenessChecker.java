package com.msp.val.dqcheck;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

/**
 * Evaluates batch dataset quality rules: minimum completeness (non-null ratio),
 * uniqueness ratio, and numeric min/max range constraints across tabular row maps.
 */
public final class DataQualityCompletenessChecker {

    public record ColumnRule(
            String column,
            double minCompleteness,
            boolean requireUnique,
            Double minNumeric,
            Double maxNumeric) {}

    public record ColumnQualityReport(
            String column,
            double completeness,
            double uniqueness,
            int outOfRangeCount,
            boolean passed,
            List<String> failures) {}

    private DataQualityCompletenessChecker() {}

    public static List<ColumnQualityReport> evaluate(List<Map<String, Object>> rows, List<ColumnRule> rules) {
        Objects.requireNonNull(rows, "rows cannot be null");
        Objects.requireNonNull(rules, "rules cannot be null");
        List<ColumnQualityReport> reports = new ArrayList<>(rules.size());
        for (ColumnRule rule : rules) {
            reports.add(evaluateColumn(rows, rule));
        }
        return List.copyOf(reports);
    }

    private static ColumnQualityReport evaluateColumn(List<Map<String, Object>> rows, ColumnRule rule) {
        int total = rows.size();
        int nonNull = 0;
        Set<Object> distinct = new HashSet<>();
        int outOfRange = 0;

        for (Map<String, Object> row : rows) {
            Object val = row.get(rule.column());
            if (val != null && !(val instanceof String s && s.isBlank())) {
                nonNull++;
                distinct.add(val);
                if ((rule.minNumeric() != null || rule.maxNumeric() != null) && val instanceof Number num) {
                    double d = num.doubleValue();
                    if ((rule.minNumeric() != null && d < rule.minNumeric())
                            || (rule.maxNumeric() != null && d > rule.maxNumeric())) {
                        outOfRange++;
                    }
                }
            }
        }
        double completeness = total == 0 ? 1.0 : (double) nonNull / total;
        double uniqueness = nonNull == 0 ? 1.0 : (double) distinct.size() / nonNull;
        List<String> failures = new ArrayList<>();
        if (completeness < rule.minCompleteness()) {
            failures.add("Completeness " + completeness + " < " + rule.minCompleteness());
        }
        if (rule.requireUnique() && distinct.size() < nonNull) {
            failures.add("Duplicate values detected");
        }
        if (outOfRange > 0) {
            failures.add(outOfRange + " values out of range");
        }
        return new ColumnQualityReport(rule.column(), completeness, uniqueness, outOfRange, failures.isEmpty(), List.copyOf(failures));
    }
}
