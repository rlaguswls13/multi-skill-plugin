package com.msp.sql.likeescape;

import java.util.Objects;

/**
 * Escapes SQL {@code LIKE} wildcard characters ({@code %}, {@code _}, {@code [}, and the escape character itself)
 * and constructs safe {@code startsWith}, {@code endsWith}, {@code contains}, and {@code exact} patterns
 * paired with a configurable SQL {@code ESCAPE} clause.
 */
public final class SqlLikeWildcardEscaper {

    /** Default SQL LIKE escape character ({@code \}). */
    public static final char DEFAULT_ESCAPE_CHAR = '\\';

    private SqlLikeWildcardEscaper() {
    }

    /**
     * Escapes {@code %}, {@code _}, {@code [}, and {@code \} using {@link #DEFAULT_ESCAPE_CHAR}.
     */
    public static String escape(String raw) {
        return escape(raw, DEFAULT_ESCAPE_CHAR, true);
    }

    /**
     * Escapes {@code %}, {@code _}, {@code [}, and {@code escapeChar} using the specified escape character.
     */
    public static String escape(String raw, char escapeChar) {
        return escape(raw, escapeChar, true);
    }

    /**
     * Escapes SQL LIKE wildcards with optional bracket ({@code [}) escaping for SQL Server compatibility.
     *
     * @param raw            raw user input string (must not be null)
     * @param escapeChar     escape character (cannot be {@code %}, {@code _}, {@code [}, {@code ]}, {@code '}, or control/whitespace)
     * @param escapeBrackets whether to escape {@code [} (recommended {@code true} for cross-DB / MSSQL safety)
     * @return escaped string safe to embed inside a LIKE bind parameter
     */
    public static String escape(String raw, char escapeChar, boolean escapeBrackets) {
        Objects.requireNonNull(raw, "raw input must not be null");
        validateEscapeChar(escapeChar);

        if (raw.isEmpty()) {
            return "";
        }

        StringBuilder sb = new StringBuilder(raw.length() + 8);
        for (int i = 0; i < raw.length(); i++) {
            char c = raw.charAt(i);
            if (c == escapeChar || c == '%' || c == '_' || (escapeBrackets && c == '[')) {
                sb.append(escapeChar);
            }
            sb.append(c);
        }
        return sb.toString();
    }

    /**
     * Builds a {@code startsWith} LIKE pattern ({@code escaped + "%"}) with default escape character.
     */
    public static LikePattern startsWith(String rawPrefix) {
        return startsWith(rawPrefix, DEFAULT_ESCAPE_CHAR);
    }

    /**
     * Builds a {@code startsWith} LIKE pattern ({@code escaped + "%"}) with a custom escape character.
     */
    public static LikePattern startsWith(String rawPrefix, char escapeChar) {
        return new LikePattern(escape(rawPrefix, escapeChar) + "%", escapeChar);
    }

    /**
     * Builds an {@code endsWith} LIKE pattern ({@code "%" + escaped}) with default escape character.
     */
    public static LikePattern endsWith(String rawSuffix) {
        return endsWith(rawSuffix, DEFAULT_ESCAPE_CHAR);
    }

    /**
     * Builds an {@code endsWith} LIKE pattern ({@code "%" + escaped}) with a custom escape character.
     */
    public static LikePattern endsWith(String rawSuffix, char escapeChar) {
        return new LikePattern("%" + escape(rawSuffix, escapeChar), escapeChar);
    }

    /**
     * Builds a {@code contains} LIKE pattern ({@code "%" + escaped + "%"}) with default escape character.
     */
    public static LikePattern contains(String rawSubstring) {
        return contains(rawSubstring, DEFAULT_ESCAPE_CHAR);
    }

    /**
     * Builds a {@code contains} LIKE pattern ({@code "%" + escaped + "%"}) with a custom escape character.
     */
    public static LikePattern contains(String rawSubstring, char escapeChar) {
        return new LikePattern("%" + escape(rawSubstring, escapeChar) + "%", escapeChar);
    }

    /**
     * Builds an exact-match LIKE pattern with all wildcards escaped.
     */
    public static LikePattern exact(String rawValue) {
        return exact(rawValue, DEFAULT_ESCAPE_CHAR);
    }

    /**
     * Builds an exact-match LIKE pattern with a custom escape character.
     */
    public static LikePattern exact(String rawValue, char escapeChar) {
        return new LikePattern(escape(rawValue, escapeChar), escapeChar);
    }

    /**
     * Formats the SQL {@code ESCAPE '<char>'} clause.
     */
    public static String escapeClause(char escapeChar) {
        validateEscapeChar(escapeChar);
        return "ESCAPE '" + escapeChar + "'";
    }

    static void validateEscapeChar(char escapeChar) {
        if (Character.isWhitespace(escapeChar) || Character.isISOControl(escapeChar)) {
            throw new IllegalArgumentException("escapeChar must not be whitespace or control character");
        }
        if (escapeChar == '%' || escapeChar == '_' || escapeChar == '[' || escapeChar == ']' || escapeChar == '\'') {
            throw new IllegalArgumentException("Disallowed LIKE escapeChar: '" + escapeChar + "'");
        }
    }
}
