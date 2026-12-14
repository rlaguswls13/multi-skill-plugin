package com.msp.val.spdx;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Set;

/**
 * Parses SPDX 2.x license expressions ({@code AND}, {@code OR}, {@code WITH}, parentheses)
 * and evaluates whether a given set of allowed licenses satisfies the expression.
 */
public final class SpdxExpressionEvaluator {

    private final List<String> tokens;
    private int pos;

    private SpdxExpressionEvaluator(List<String> tokens) {
        this.tokens = tokens;
    }

    public static boolean isSatisfiedBy(String spdxExpression, Set<String> allowedLicenses) {
        Objects.requireNonNull(spdxExpression, "spdxExpression");
        Objects.requireNonNull(allowedLicenses, "allowedLicenses");
        List<String> tokens = tokenize(spdxExpression);
        if (tokens.isEmpty()) throw new IllegalArgumentException("SPDX expression must not be blank");
        SpdxExpressionEvaluator eval = new SpdxExpressionEvaluator(tokens);
        boolean res = eval.parseOr(allowedLicenses);
        if (eval.pos != tokens.size()) {
            throw new IllegalArgumentException("Unexpected trailing token: " + tokens.get(eval.pos));
        }
        return res;
    }

    private boolean parseOr(Set<String> allowed) {
        boolean left = parseAnd(allowed);
        while (pos < tokens.size() && tokens.get(pos).equalsIgnoreCase("OR")) {
            pos++;
            boolean right = parseAnd(allowed);
            left = left || right;
        }
        return left;
    }

    private boolean parseAnd(Set<String> allowed) {
        boolean left = parsePrimary(allowed);
        while (pos < tokens.size() && tokens.get(pos).equalsIgnoreCase("AND")) {
            pos++;
            boolean right = parsePrimary(allowed);
            left = left && right;
        }
        return left;
    }

    private boolean parsePrimary(Set<String> allowed) {
        if (pos >= tokens.size()) throw new IllegalArgumentException("Unexpected end of SPDX expression");
        String tok = tokens.get(pos++);
        if (tok.equals("(")) {
            boolean inner = parseOr(allowed);
            if (pos >= tokens.size() || !tokens.get(pos++).equals(")")) {
                throw new IllegalArgumentException("Missing closing ')'");
            }
            return inner;
        }
        if (pos + 1 < tokens.size() && tokens.get(pos).equalsIgnoreCase("WITH")) {
            pos++; // skip WITH
            String exception = tokens.get(pos++);
            String combined = tok + " WITH " + exception;
            return allowed.contains(combined) || allowed.contains(tok);
        }
        return allowed.contains(tok);
    }

    private static List<String> tokenize(String expr) {
        List<String> out = new ArrayList<>();
        StringBuilder cur = new StringBuilder();
        for (int i = 0; i < expr.length(); i++) {
            char c = expr.charAt(i);
            if (c == '(' || c == ')') {
                if (cur.length() > 0) { out.add(cur.toString()); cur.setLength(0); }
                out.add(String.valueOf(c));
            } else if (Character.isWhitespace(c)) {
                if (cur.length() > 0) { out.add(cur.toString()); cur.setLength(0); }
            } else {
                cur.append(c);
            }
        }
        if (cur.length() > 0) out.add(cur.toString());
        return out;
    }
}
