package com.msp.dsl.crontablint;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

/**
 * Pure Java system crontab file parser and linter supporting {@code KEY=VALUE} environment
 * declarations, {@code @macro} schedules, and 5-field POSIX cron entries.
 */
public final class CrontabFileParserLinter {

    public record CronEntry(int lineNumber, String schedule, String command) {}

    public record LintError(int lineNumber, String message) {}

    public record ParseResult(Map<String, String> envVars, List<CronEntry> entries, List<LintError> errors) {
        public boolean isValid() {
            return errors.isEmpty();
        }
    }

    private static final Set<String> MACROS = Set.of(
            "@reboot", "@yearly", "@annually", "@monthly", "@weekly", "@daily", "@midnight", "@hourly");

    private static final int[][] FIELD_BOUNDS = {
            {0, 59}, // minute
            {0, 23}, // hour
            {1, 31}, // day of month
            {1, 12}, // month
            {0, 7}   // day of week (0 and 7 = Sunday)
    };

    private CrontabFileParserLinter() {
    }

    public static ParseResult parseAndLint(String crontabText) {
        Objects.requireNonNull(crontabText, "crontabText must not be null");
        String[] lines = crontabText.replace("\r\n", "\n").split("\n", -1);
        Map<String, String> env = new LinkedHashMap<>();
        List<CronEntry> entries = new ArrayList<>();
        List<LintError> errors = new ArrayList<>();

        for (int i = 0; i < lines.length; i++) {
            int lineNo = i + 1;
            String trimmed = lines[i].trim();
            if (trimmed.isEmpty() || trimmed.startsWith("#")) {
                continue;
            }
            if (isEnvLine(trimmed)) {
                int eq = trimmed.indexOf('=');
                String k = trimmed.substring(0, eq).trim();
                String v = stripQuotes(trimmed.substring(eq + 1).trim());
                env.put(k, v);
                continue;
            }
            if (trimmed.startsWith("@")) {
                String[] parts = trimmed.split("\\s+", 2);
                if (!MACROS.contains(parts[0].toLowerCase())) {
                    errors.add(new LintError(lineNo, "Unknown crontab macro: " + parts[0]));
                } else if (parts.length < 2 || parts[1].isBlank()) {
                    errors.add(new LintError(lineNo, "Missing command for macro: " + parts[0]));
                } else {
                    entries.add(new CronEntry(lineNo, parts[0], parts[1].trim()));
                }
                continue;
            }
            String[] parts = trimmed.split("\\s+", 6);
            if (parts.length < 6) {
                errors.add(new LintError(lineNo, "Expected 5 schedule fields plus command"));
                continue;
            }
            boolean valid = true;
            for (int f = 0; f < 5; f++) {
                if (!isValidField(parts[f], FIELD_BOUNDS[f][0], FIELD_BOUNDS[f][1])) {
                    errors.add(new LintError(lineNo, "Invalid cron field #" + (f + 1) + ": " + parts[f]));
                    valid = false;
                }
            }
            if (valid) {
                String sched = String.join(" ", parts[0], parts[1], parts[2], parts[3], parts[4]);
                entries.add(new CronEntry(lineNo, sched, parts[5].trim()));
            }
        }
        return new ParseResult(Map.copyOf(env), List.copyOf(entries), List.copyOf(errors));
    }

    private static boolean isEnvLine(String line) {
        int eq = line.indexOf('=');
        if (eq <= 0) return false;
        String key = line.substring(0, eq).trim();
        return key.matches("[A-Za-z_][A-Za-z0-9_]*");
    }

    private static String stripQuotes(String s) {
        if (s.length() >= 2 && ((s.startsWith("\"") && s.endsWith("\"")) || (s.startsWith("'") && s.endsWith("'")))) {
            return s.substring(1, s.length() - 1);
        }
        return s;
    }

    private static boolean isValidField(String field, int min, int max) {
        for (String item : field.split(",")) {
            String[] stepParts = item.split("/");
            if (stepParts.length > 2) return false;
            if (stepParts.length == 2) {
                Integer step = parseInt(stepParts[1]);
                if (step == null || step <= 0) return false;
            }
            String range = stepParts[0];
            if ("*".equals(range)) continue;
            String[] bounds = range.split("-");
            if (bounds.length == 1) {
                Integer v = parseInt(bounds[0]);
                if (v == null || v < min || v > max) return false;
            } else if (bounds.length == 2) {
                Integer a = parseInt(bounds[0]);
                Integer b = parseInt(bounds[1]);
                if (a == null || b == null || a < min || b > max || a > b) return false;
            } else {
                return false;
            }
        }
        return true;
    }

    private static Integer parseInt(String s) {
        try {
            return Integer.parseInt(s);
        } catch (NumberFormatException e) {
            return null;
        }
    }
}
