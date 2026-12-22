package com.msp.sql.tsquery;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.regex.Pattern;

/**
 * Sanitizes untrusted user search input into safe PostgreSQL {@code to_tsquery} expressions,
 * preventing syntax errors and operator injection while supporting AND, OR, PHRASE, and prefix matching.
 */
public final class TsQuerySanitizerBuilder {

    public enum JoinMode {
        AND(" & "),
        OR(" | "),
        PHRASE(" <-> ");

        private final String op;

        JoinMode(String op) {
            this.op = op;
        }

        public String operator() {
            return op;
        }
    }

    private static final Pattern TOKEN_CLEANER = Pattern.compile("[^\\p{L}\\p{Nd}_-]+");

    private TsQuerySanitizerBuilder() {}

    public static List<String> sanitizeTokens(String rawInput) {
        if (rawInput == null || rawInput.isBlank()) {
            return List.of();
        }
        String[] parts = rawInput.trim().split("\\s+");
        List<String> out = new ArrayList<>();
        for (String p : parts) {
            String cleaned = TOKEN_CLEANER.matcher(p).replaceAll("").replaceAll("^-+|-+$", "");
            if (!cleaned.isEmpty()) {
                out.add(cleaned);
            }
        }
        return List.copyOf(out);
    }

    public static String buildTsQuery(String rawInput, JoinMode mode, boolean prefixMatch) {
        Objects.requireNonNull(mode, "mode cannot be null");
        List<String> tokens = sanitizeTokens(rawInput);
        if (tokens.isEmpty()) {
            return "";
        }
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < tokens.size(); i++) {
            if (i > 0) {
                sb.append(mode.operator());
            }
            sb.append(tokens.get(i));
            if (prefixMatch) {
                sb.append(":*");
            }
        }
        return sb.toString();
    }

    public static String buildSqlPredicate(String tsVectorColumn, String regConfig) {
        validateIdentifier(tsVectorColumn);
        validateIdentifier(regConfig);
        return tsVectorColumn + " @@ to_tsquery('" + regConfig + "', ?)";
    }

    private static void validateIdentifier(String id) {
        if (id == null || !id.matches("[A-Za-z_][A-Za-z0-9_]*")) {
            throw new IllegalArgumentException("Invalid SQL identifier: " + id);
        }
    }
}
