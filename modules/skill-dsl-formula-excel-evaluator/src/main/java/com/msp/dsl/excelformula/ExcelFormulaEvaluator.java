package com.msp.dsl.excelformula;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;

/**
 * Lightweight Excel-style formula parser and evaluator supporting arithmetic ({@code + - * /}),
 * comparisons ({@code > >= < <= = <>}), cell references ({@code A1}), and functions
 * ({@code SUM}, {@code AVERAGE}, {@code MIN}, {@code MAX}, {@code ABS}, {@code IF}).
 */
public final class ExcelFormulaEvaluator {

    private final String expr;
    private final Map<String, Double> cells;
    private int pos;

    private ExcelFormulaEvaluator(String expr, Map<String, Double> cells) {
        this.expr = expr;
        this.cells = cells;
    }

    public static double evaluate(String formula, Map<String, Double> cellValues) {
        Objects.requireNonNull(formula, "formula");
        Objects.requireNonNull(cellValues, "cellValues");
        String body = formula.trim();
        if (body.startsWith("=")) body = body.substring(1).trim();
        if (body.isEmpty()) throw new IllegalArgumentException("Formula must not be blank");
        ExcelFormulaEvaluator parser = new ExcelFormulaEvaluator(body, cellValues);
        double res = parser.parseComparison();
        parser.skipWs();
        if (parser.pos != parser.expr.length()) {
            throw new IllegalArgumentException("Unexpected token at pos " + parser.pos);
        }
        return res;
    }

    private double parseComparison() {
        double left = parseAddSub();
        skipWs();
        if (match(">=")) return left >= parseAddSub() ? 1.0 : 0.0;
        if (match("<=")) return left <= parseAddSub() ? 1.0 : 0.0;
        if (match("<>")) return Math.abs(left - parseAddSub()) > 1e-9 ? 1.0 : 0.0;
        if (match(">")) return left > parseAddSub() ? 1.0 : 0.0;
        if (match("<")) return left < parseAddSub() ? 1.0 : 0.0;
        if (match("=")) return Math.abs(left - parseAddSub()) <= 1e-9 ? 1.0 : 0.0;
        return left;
    }

    private double parseAddSub() {
        double val = parseMulDiv();
        while (true) {
            skipWs();
            if (match("+")) val += parseMulDiv();
            else if (match("-")) val -= parseMulDiv();
            else break;
        }
        return val;
    }

    private double parseMulDiv() {
        double val = parseUnary();
        while (true) {
            skipWs();
            if (match("*")) val *= parseUnary();
            else if (match("/")) {
                double d = parseUnary();
                if (d == 0.0) throw new ArithmeticException("Division by zero");
                val /= d;
            } else break;
        }
        return val;
    }

    private double parseUnary() {
        skipWs();
        if (match("-")) return -parseUnary();
        if (match("+")) return parseUnary();
        return parsePrimary();
    }

    private double parsePrimary() {
        skipWs();
        if (match("(")) {
            double v = parseComparison();
            skipWs();
            if (!match(")")) throw new IllegalArgumentException("Missing ')'");
            return v;
        }
        if (pos < expr.length() && (Character.isDigit(expr.charAt(pos)) || expr.charAt(pos) == '.')) {
            int start = pos;
            while (pos < expr.length() && (Character.isDigit(expr.charAt(pos)) || expr.charAt(pos) == '.')) pos++;
            return Double.parseDouble(expr.substring(start, pos));
        }
        if (pos < expr.length() && Character.isLetter(expr.charAt(pos))) {
            int start = pos;
            while (pos < expr.length() && (Character.isLetterOrDigit(expr.charAt(pos)) || expr.charAt(pos) == '_')) pos++;
            String ident = expr.substring(start, pos).toUpperCase(Locale.ROOT);
            skipWs();
            if (match("(")) {
                List<Double> args = new ArrayList<>();
                skipWs();
                if (!peek(')')) {
                    do {
                        args.add(parseComparison());
                        skipWs();
                    } while (match(","));
                }
                if (!match(")")) throw new IllegalArgumentException("Missing ')' for function " + ident);
                return invokeFunction(ident, args);
            }
            Double cellVal = cells.get(ident);
            if (cellVal == null) throw new IllegalArgumentException("Unknown cell reference: " + ident);
            return cellVal;
        }
        throw new IllegalArgumentException("Unexpected character at pos " + pos);
    }

    private double invokeFunction(String name, List<Double> args) {
        return switch (name) {
            case "SUM" -> args.stream().mapToDouble(Double::doubleValue).sum();
            case "AVERAGE" -> args.stream().mapToDouble(Double::doubleValue).average().orElse(0.0);
            case "MIN" -> args.stream().mapToDouble(Double::doubleValue).min().orElse(0.0);
            case "MAX" -> args.stream().mapToDouble(Double::doubleValue).max().orElse(0.0);
            case "ABS" -> Math.abs(args.get(0));
            case "IF" -> args.get(0) != 0.0 ? args.get(1) : args.get(2);
            default -> throw new IllegalArgumentException("Unsupported Excel function: " + name);
        };
    }

    private void skipWs() { while (pos < expr.length() && Character.isWhitespace(expr.charAt(pos))) pos++; }
    private boolean peek(char c) { return pos < expr.length() && expr.charAt(pos) == c; }
    private boolean match(String s) {
        if (expr.startsWith(s, pos)) { pos += s.length(); return true; }
        return false;
    }
}
