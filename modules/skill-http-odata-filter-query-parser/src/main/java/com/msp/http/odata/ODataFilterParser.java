package com.msp.http.odata;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;

/**
 * OData v4 $filter expression parser &amp; evaluator supporting eq, ne, gt, ge, lt, le,
 * and, or, not, parentheses, and contains/startswith/endswith functions (Pure Java 21).
 */
public final class ODataFilterParser {

    @FunctionalInterface
    public interface FilterExpr {
        boolean evaluate(Map<String, ?> record);
    }

    private enum TokType { IDENT, STRING, NUMBER, LPAREN, RPAREN, COMMA, EOF }
    private record Token(TokType type, String text) {}

    private ODataFilterParser() {
    }

    public static FilterExpr parse(String expression) {
        Objects.requireNonNull(expression, "expression");
        List<Token> tokens = tokenize(expression);
        Parser parser = new Parser(tokens);
        FilterExpr expr = parser.parseOr();
        if (parser.peek().type() != TokType.EOF) {
            throw new IllegalArgumentException("Unexpected trailing token: " + parser.peek().text());
        }
        return expr;
    }

    public static boolean matches(String expression, Map<String, ?> record) {
        return parse(expression).evaluate(Objects.requireNonNull(record, "record"));
    }

    private static List<Token> tokenize(String s) {
        List<Token> out = new ArrayList<>();
        int i = 0;
        while (i < s.length()) {
            char c = s.charAt(i);
            if (Character.isWhitespace(c)) { i++; continue; }
            if (c == '(') { out.add(new Token(TokType.LPAREN, "(")); i++; continue; }
            if (c == ')') { out.add(new Token(TokType.RPAREN, ")")); i++; continue; }
            if (c == ',') { out.add(new Token(TokType.COMMA, ",")); i++; continue; }
            if (c == '\'') {
                StringBuilder sb = new StringBuilder();
                i++;
                boolean closed = false;
                while (i < s.length()) {
                    if (s.charAt(i) == '\'') {
                        if (i + 1 < s.length() && s.charAt(i + 1) == '\'') {
                            sb.append('\'');
                            i += 2;
                        } else {
                            i++;
                            closed = true;
                            break;
                        }
                    } else {
                        sb.append(s.charAt(i++));
                    }
                }
                if (!closed) throw new IllegalArgumentException("Unterminated string literal");
                out.add(new Token(TokType.STRING, sb.toString()));
                continue;
            }
            if (c == '-' || Character.isDigit(c)) {
                int start = i++;
                while (i < s.length() && (Character.isDigit(s.charAt(i)) || s.charAt(i) == '.')) i++;
                out.add(new Token(TokType.NUMBER, s.substring(start, i)));
                continue;
            }
            if (Character.isLetter(c) || c == '_') {
                int start = i++;
                while (i < s.length() && (Character.isLetterOrDigit(s.charAt(i)) || s.charAt(i) == '_' || s.charAt(i) == '/')) i++;
                out.add(new Token(TokType.IDENT, s.substring(start, i)));
                continue;
            }
            throw new IllegalArgumentException("Unexpected character in $filter: " + c);
        }
        out.add(new Token(TokType.EOF, ""));
        return out;
    }

    private static final class Parser {
        private final List<Token> tokens;
        private int pos = 0;

        Parser(List<Token> tokens) {
            this.tokens = tokens;
        }

        Token peek() { return tokens.get(pos); }
        Token next() { return tokens.get(pos++); }

        FilterExpr parseOr() {
            FilterExpr left = parseAnd();
            while (peek().type() == TokType.IDENT && peek().text().equalsIgnoreCase("or")) {
                next();
                FilterExpr right = parseAnd();
                FilterExpr l = left;
                left = rec -> l.evaluate(rec) || right.evaluate(rec);
            }
            return left;
        }

        FilterExpr parseAnd() {
            FilterExpr left = parseNot();
            while (peek().type() == TokType.IDENT && peek().text().equalsIgnoreCase("and")) {
                next();
                FilterExpr right = parseNot();
                FilterExpr l = left;
                left = rec -> l.evaluate(rec) && right.evaluate(rec);
            }
            return left;
        }

        FilterExpr parseNot() {
            if (peek().type() == TokType.IDENT && peek().text().equalsIgnoreCase("not")) {
                next();
                FilterExpr inner = parseNot();
                return rec -> !inner.evaluate(rec);
            }
            return parsePrimary();
        }

        FilterExpr parsePrimary() {
            if (peek().type() == TokType.LPAREN) {
                next();
                FilterExpr inner = parseOr();
                if (next().type() != TokType.RPAREN) {
                    throw new IllegalArgumentException("Expected closing ')'");
                }
                return inner;
            }
            Token first = next();
            if (first.type() != TokType.IDENT) {
                throw new IllegalArgumentException("Expected field or function name, got: " + first.text());
            }
            if (peek().type() == TokType.LPAREN) {
                return parseFunction(first.text().toLowerCase(Locale.ROOT));
            }
            String field = first.text();
            Token opTok = next();
            if (opTok.type() != TokType.IDENT) {
                throw new IllegalArgumentException("Expected comparison operator, got: " + opTok.text());
            }
            String op = opTok.text().toLowerCase(Locale.ROOT);
            Object rhs = parseLiteral();
            return rec -> compare(rec.get(field), op, rhs);
        }

        private FilterExpr parseFunction(String fn) {
            next(); // '('
            Token fieldTok = next();
            if (fieldTok.type() != TokType.IDENT) throw new IllegalArgumentException("Expected field in " + fn);
            if (next().type() != TokType.COMMA) throw new IllegalArgumentException("Expected ',' in " + fn);
            Object arg = parseLiteral();
            if (next().type() != TokType.RPAREN) throw new IllegalArgumentException("Expected ')' in " + fn);
            String field = fieldTok.text();
            String needle = String.valueOf(arg);
            return switch (fn) {
                case "contains" -> rec -> rec.get(field) != null && String.valueOf(rec.get(field)).contains(needle);
                case "startswith" -> rec -> rec.get(field) != null && String.valueOf(rec.get(field)).startsWith(needle);
                case "endswith" -> rec -> rec.get(field) != null && String.valueOf(rec.get(field)).endsWith(needle);
                default -> throw new IllegalArgumentException("Unsupported OData function: " + fn);
            };
        }

        private Object parseLiteral() {
            Token t = next();
            return switch (t.type()) {
                case STRING -> t.text();
                case NUMBER -> Double.parseDouble(t.text());
                case IDENT -> {
                    if (t.text().equalsIgnoreCase("true")) yield Boolean.TRUE;
                    if (t.text().equalsIgnoreCase("false")) yield Boolean.FALSE;
                    if (t.text().equalsIgnoreCase("null")) yield null;
                    throw new IllegalArgumentException("Invalid literal: " + t.text());
                }
                default -> throw new IllegalArgumentException("Expected literal, got: " + t.text());
            };
        }

        private static boolean compare(Object lhs, String op, Object rhs) {
            if ("eq".equals(op)) {
                if (lhs instanceof Number n1 && rhs instanceof Number n2) {
                    return Double.compare(n1.doubleValue(), n2.doubleValue()) == 0;
                }
                return Objects.equals(lhs, rhs);
            }
            if ("ne".equals(op)) {
                return !compare(lhs, "eq", rhs);
            }
            if (lhs instanceof Number n1 && rhs instanceof Number n2) {
                int cmp = Double.compare(n1.doubleValue(), n2.doubleValue());
                return switch (op) {
                    case "gt" -> cmp > 0;
                    case "ge" -> cmp >= 0;
                    case "lt" -> cmp < 0;
                    case "le" -> cmp <= 0;
                    default -> throw new IllegalArgumentException("Unsupported operator: " + op);
                };
            }
            throw new IllegalArgumentException("Numeric operands required for operator: " + op);
        }
    }
}
