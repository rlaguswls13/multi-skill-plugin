package com.msp.sql.splitter;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Objects;

/**
 * Splits multi-statement SQL scripts respecting string literals, comments, $$ blocks, and DELIMITER directives.
 */
public final class SqlScriptStatementSplitter {

    private SqlScriptStatementSplitter() {
    }

    public static List<String> split(String script) {
        Objects.requireNonNull(script, "script must not be null");
        List<String> statements = new ArrayList<>();
        String delimiter = ";";
        StringBuilder current = new StringBuilder();
        boolean inSingle = false;
        boolean inDouble = false;
        boolean inDollar = false;
        boolean inBlockComment = false;

        String[] lines = script.split("\\R", -1);
        for (int li = 0; li < lines.length; li++) {
            String line = lines[li];
            if (!inSingle && !inDouble && !inDollar && !inBlockComment) {
                String trimmed = line.trim();
                if (trimmed.toUpperCase(Locale.ROOT).startsWith("DELIMITER ")) {
                    delimiter = trimmed.substring("DELIMITER ".length()).trim();
                    continue;
                }
            }
            int len = line.length();
            for (int i = 0; i < len; i++) {
                char c = line.charAt(i);
                char next = (i + 1 < len) ? line.charAt(i + 1) : '\0';

                if (inBlockComment) {
                    current.append(c);
                    if (c == '*' && next == '/') {
                        current.append(next);
                        inBlockComment = false;
                        i++;
                    }
                    continue;
                }
                if (!inSingle && !inDouble && !inDollar) {
                    if (c == '-' && next == '-') {
                        break; // ignore rest of line
                    }
                    if (c == '/' && next == '*') {
                        inBlockComment = true;
                        current.append("/*");
                        i++;
                        continue;
                    }
                    if (line.startsWith(delimiter, i)) {
                        String stmt = current.toString().trim();
                        if (!stmt.isEmpty()) statements.add(stmt);
                        current.setLength(0);
                        i += delimiter.length() - 1;
                        continue;
                    }
                }
                if (!inDouble && !inDollar && c == '\'') {
                    current.append(c);
                    if (inSingle && next == '\'') {
                        current.append(next);
                        i++;
                    } else {
                        inSingle = !inSingle;
                    }
                    continue;
                }
                if (!inSingle && !inDollar && c == '"') {
                    inDouble = !inDouble;
                    current.append(c);
                    continue;
                }
                if (!inSingle && !inDouble && c == '$' && next == '$') {
                    inDollar = !inDollar;
                    current.append("$$");
                    i++;
                    continue;
                }
                current.append(c);
            }
            if (current.length() > 0 && li < lines.length - 1) {
                current.append('\n');
            }
        }
        String tail = current.toString().trim();
        if (!tail.isEmpty()) statements.add(tail);
        return List.copyOf(statements);
    }
}
