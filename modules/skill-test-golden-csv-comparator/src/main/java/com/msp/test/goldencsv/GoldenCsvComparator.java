package com.msp.test.goldencsv;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

/**
 * Golden CSV assertion comparator that ignores column ordering and tolerates floating-point
 * rounding differences within a configurable {@code numericEpsilon}.
 */
public final class GoldenCsvComparator {

    public record ComparisonResult(boolean equal, List<String> differences) {}

    private GoldenCsvComparator() {}

    public static ComparisonResult compare(String expectedCsv, String actualCsv, double numericEpsilon) {
        Objects.requireNonNull(expectedCsv, "expectedCsv cannot be null");
        Objects.requireNonNull(actualCsv, "actualCsv cannot be null");
        if (numericEpsilon < 0.0) {
            throw new IllegalArgumentException("numericEpsilon cannot be negative");
        }
        List<Map<String, String>> expRows = parseCsv(expectedCsv);
        List<Map<String, String>> actRows = parseCsv(actualCsv);
        List<String> diffs = new ArrayList<>();

        if (expRows.size() != actRows.size()) {
            diffs.add("Row count mismatch: expected " + expRows.size() + " but got " + actRows.size());
        }
        int common = Math.min(expRows.size(), actRows.size());
        for (int r = 0; r < common; r++) {
            Map<String, String> er = expRows.get(r);
            Map<String, String> ar = actRows.get(r);
            if (!er.keySet().equals(ar.keySet())) {
                diffs.add("Row " + r + " header mismatch: expected " + er.keySet() + " vs " + ar.keySet());
                continue;
            }
            for (String col : er.keySet()) {
                String ev = er.get(col);
                String av = ar.get(col);
                if (!cellsEqual(ev, av, numericEpsilon)) {
                    diffs.add("Row " + r + " col '" + col + "': expected '" + ev + "' but got '" + av + "'");
                }
            }
        }
        return new ComparisonResult(diffs.isEmpty(), List.copyOf(diffs));
    }

    private static boolean cellsEqual(String a, String b, double eps) {
        if (Objects.equals(a, b)) return true;
        if (a == null || b == null) return false;
        try {
            double da = Double.parseDouble(a);
            double db = Double.parseDouble(b);
            return Math.abs(da - db) <= eps;
        } catch (NumberFormatException ignored) {
            return false;
        }
    }

    private static List<Map<String, String>> parseCsv(String csv) {
        List<String> lines = csv.replace("\r\n", "\n").lines()
                .map(String::trim)
                .filter(l -> !l.isEmpty())
                .toList();
        if (lines.isEmpty()) return List.of();
        String[] headers = lines.get(0).split(",", -1);
        List<Map<String, String>> rows = new ArrayList<>();
        for (int i = 1; i < lines.size(); i++) {
            String[] cols = lines.get(i).split(",", -1);
            Map<String, String> row = new LinkedHashMap<>();
            for (int c = 0; c < headers.length; c++) {
                row.put(headers[c].trim(), c < cols.length ? cols[c].trim() : "");
            }
            rows.add(row);
        }
        return rows;
    }
}
