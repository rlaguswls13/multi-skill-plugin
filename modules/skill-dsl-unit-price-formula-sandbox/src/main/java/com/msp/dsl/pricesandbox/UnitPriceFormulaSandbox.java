package com.msp.dsl.pricesandbox;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

/**
 * Safely evaluates user-authored pricing formulas (e.g. {@code base * qty * (1 - discount) + shipping})
 * with BigDecimal precision, an explicit variable allowlist, and a maximum operation budget.
 */
public final class UnitPriceFormulaSandbox {

    private final Set<String> allowedVariables;
    private final int maxOperations;
    private final int scale;

    public UnitPriceFormulaSandbox(Set<String> allowedVariables, int maxOperations, int scale) {
        this.allowedVariables = Set.copyOf(Objects.requireNonNull(allowedVariables, "allowedVariables"));
        if (maxOperations <= 0 || scale < 0) throw new IllegalArgumentException("Invalid sandbox limits");
        this.maxOperations = maxOperations;
        this.scale = scale;
    }

    public BigDecimal evaluate(String formula, Map<String, BigDecimal> variables) {
        Objects.requireNonNull(formula, "formula");
        Objects.requireNonNull(variables, "variables");
        Parser p = new Parser(formula.trim(), variables);
        BigDecimal res = p.parseExpr();
        p.skipWs();
        if (p.pos != p.src.length()) throw new IllegalArgumentException("Unexpected trailing characters");
        return res.setScale(scale, RoundingMode.HALF_EVEN);
    }

    private final class Parser {
        final String src;
        final Map<String, BigDecimal> vars;
        int pos;
        int ops;

        Parser(String src, Map<String, BigDecimal> vars) { this.src = src; this.vars = vars; }

        private void countOp() {
            if (++ops > maxOperations) {
                throw new SecurityException("Formula exceeded max operation budget: " + maxOperations);
            }
        }

        BigDecimal parseExpr() {
            BigDecimal v = parseTerm();
            while (true) {
                skipWs();
                if (match('+')) { countOp(); v = v.add(parseTerm()); }
                else if (match('-')) { countOp(); v = v.subtract(parseTerm()); }
                else break;
            }
            return v;
        }

        BigDecimal parseTerm() {
            BigDecimal v = parseFactor();
            while (true) {
                skipWs();
                if (match('*')) { countOp(); v = v.multiply(parseFactor()); }
                else if (match('/')) {
                    countOp();
                    BigDecimal d = parseFactor();
                    if (d.signum() == 0) throw new ArithmeticException("Division by zero");
                    v = v.divide(d, scale + 4, RoundingMode.HALF_EVEN);
                } else break;
            }
            return v;
        }

        BigDecimal parseFactor() {
            skipWs();
            if (match('(')) {
                BigDecimal v = parseExpr();
                skipWs();
                if (!match(')')) throw new IllegalArgumentException("Missing ')'");
                return v;
            }
            if (match('-')) { countOp(); return parseFactor().negate(); }
            if (pos < src.length() && (Character.isDigit(src.charAt(pos)) || src.charAt(pos) == '.')) {
                int s = pos;
                while (pos < src.length() && (Character.isDigit(src.charAt(pos)) || src.charAt(pos) == '.')) pos++;
                return new BigDecimal(src.substring(s, pos));
            }
            if (pos < src.length() && (Character.isLetter(src.charAt(pos)) || src.charAt(pos) == '_')) {
                int s = pos;
                while (pos < src.length() && (Character.isLetterOrDigit(src.charAt(pos)) || src.charAt(pos) == '_')) pos++;
                String name = src.substring(s, pos);
                if (!allowedVariables.contains(name)) {
                    throw new SecurityException("Variable not in allowlist: " + name);
                }
                BigDecimal val = vars.get(name);
                if (val == null) throw new IllegalArgumentException("Missing value for variable: " + name);
                return val;
            }
            throw new IllegalArgumentException("Unexpected token at pos " + pos);
        }

        void skipWs() { while (pos < src.length() && Character.isWhitespace(src.charAt(pos))) pos++; }
        boolean match(char c) { if (pos < src.length() && src.charAt(pos) == c) { pos++; return true; } return false; }
    }
}
