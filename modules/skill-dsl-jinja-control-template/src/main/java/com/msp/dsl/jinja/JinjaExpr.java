package com.msp.dsl.jinja;

import java.lang.reflect.Array;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * Internal expression tokenizer, recursive-descent parser, and evaluator for Jinja templates.
 */
final class JinjaExpr {

    private JinjaExpr() {
    }

    enum TokType {
        IDENT, NUMBER, STRING,
        PIPE, DOT, COMMA, LPAREN, RPAREN, LBRACKET, RBRACKET,
        PLUS, MINUS, STAR, SLASH, PERCENT, TILDE,
        EQ, NEQ, LT, LTE, GT, GTE,
        EOF
    }

    record Token(TokType type, String text) {
    }

    static List<Token> tokenize(String expr) {
        List<Token> tokens = new ArrayList<>();
        int i = 0;
        int len = expr.length();
        while (i < len) {
            char c = expr.charAt(i);
            if (Character.isWhitespace(c)) {
                i++;
                continue;
            }
            if (c == '\'' || c == '"') {
                char quote = c;
                StringBuilder sb = new StringBuilder();
                i++;
                boolean closed = false;
                while (i < len) {
                    char ch = expr.charAt(i++);
                    if (ch == '\\' && i < len) {
                        char esc = expr.charAt(i++);
                        switch (esc) {
                            case 'n' -> sb.append('\n');
                            case 't' -> sb.append('\t');
                            case 'r' -> sb.append('\r');
                            default -> sb.append(esc);
                        }
                    } else if (ch == quote) {
                        closed = true;
                        break;
                    } else {
                        sb.append(ch);
                    }
                }
                if (!closed) {
                    throw new JinjaException("Unterminated string literal in expression: " + expr);
                }
                tokens.add(new Token(TokType.STRING, sb.toString()));
                continue;
            }
            if (Character.isDigit(c)) {
                int start = i;
                while (i < len && Character.isDigit(expr.charAt(i))) {
                    i++;
                }
                if (i < len && expr.charAt(i) == '.' && i + 1 < len && Character.isDigit(expr.charAt(i + 1))) {
                    i++;
                    while (i < len && Character.isDigit(expr.charAt(i))) {
                        i++;
                    }
                }
                tokens.add(new Token(TokType.NUMBER, expr.substring(start, i)));
                continue;
            }
            if (Character.isLetter(c) || c == '_') {
                int start = i;
                while (i < len && (Character.isLetterOrDigit(expr.charAt(i)) || expr.charAt(i) == '_')) {
                    i++;
                }
                tokens.add(new Token(TokType.IDENT, expr.substring(start, i)));
                continue;
            }
            if (i + 1 < len) {
                String two = expr.substring(i, i + 2);
                switch (two) {
                    case "==" -> { tokens.add(new Token(TokType.EQ, two)); i += 2; continue; }
                    case "!=" -> { tokens.add(new Token(TokType.NEQ, two)); i += 2; continue; }
                    case "<=" -> { tokens.add(new Token(TokType.LTE, two)); i += 2; continue; }
                    case ">=" -> { tokens.add(new Token(TokType.GTE, two)); i += 2; continue; }
                }
            }
            switch (c) {
                case '|' -> tokens.add(new Token(TokType.PIPE, "|"));
                case '.' -> tokens.add(new Token(TokType.DOT, "."));
                case ',' -> tokens.add(new Token(TokType.COMMA, ","));
                case '(' -> tokens.add(new Token(TokType.LPAREN, "("));
                case ')' -> tokens.add(new Token(TokType.RPAREN, ")"));
                case '[' -> tokens.add(new Token(TokType.LBRACKET, "["));
                case ']' -> tokens.add(new Token(TokType.RBRACKET, "]"));
                case '+' -> tokens.add(new Token(TokType.PLUS, "+"));
                case '-' -> tokens.add(new Token(TokType.MINUS, "-"));
                case '*' -> tokens.add(new Token(TokType.STAR, "*"));
                case '/' -> tokens.add(new Token(TokType.SLASH, "/"));
                case '%' -> tokens.add(new Token(TokType.PERCENT, "%"));
                case '~' -> tokens.add(new Token(TokType.TILDE, "~"));
                case '<' -> tokens.add(new Token(TokType.LT, "<"));
                case '>' -> tokens.add(new Token(TokType.GT, ">"));
                default -> throw new JinjaException("Unexpected character '" + c + "' in expression: " + expr);
            }
            i++;
        }
        tokens.add(new Token(TokType.EOF, ""));
        return tokens;
    }

    static Object evaluate(String expr, Map<String, Object> env, Map<String, JinjaFilter> filters) {
        List<Token> tokens = tokenize(expr);
        Evaluator eval = new Evaluator(tokens, env, filters);
        Object result = eval.parsePipe();
        if (eval.peek().type() != TokType.EOF) {
            throw new JinjaException("Unexpected token '" + eval.peek().text() + "' in expression: " + expr);
        }
        return result;
    }

    private static final class Evaluator {
        private final List<Token> tokens;
        private final Map<String, Object> env;
        private final Map<String, JinjaFilter> filters;
        private int pos = 0;

        Evaluator(List<Token> tokens, Map<String, Object> env, Map<String, JinjaFilter> filters) {
            this.tokens = tokens;
            this.env = env;
            this.filters = filters;
        }

        Token peek() {
            return tokens.get(pos);
        }

        Token next() {
            return tokens.get(pos++);
        }

        boolean match(TokType type) {
            if (peek().type() == type) {
                pos++;
                return true;
            }
            return false;
        }

        boolean matchKeyword(String kw) {
            if (peek().type() == TokType.IDENT && peek().text().equals(kw)) {
                pos++;
                return true;
            }
            return false;
        }

        Object parsePipe() {
            Object value = parseOr();
            while (match(TokType.PIPE)) {
                if (peek().type() != TokType.IDENT) {
                    throw new JinjaException("Expected filter name after '|'");
                }
                String filterName = next().text();
                List<Object> args = new ArrayList<>();
                if (match(TokType.LPAREN)) {
                    if (peek().type() != TokType.RPAREN) {
                        args.add(parseOr());
                        while (match(TokType.COMMA)) {
                            args.add(parseOr());
                        }
                    }
                    if (!match(TokType.RPAREN)) {
                        throw new JinjaException("Expected ')' after filter arguments for '" + filterName + "'");
                    }
                }
                JinjaFilter filter = filters.get(filterName);
                if (filter == null) {
                    throw new JinjaException("Unknown Jinja filter: " + filterName);
                }
                value = filter.apply(value, List.copyOf(args));
            }
            return value;
        }

        Object parseOr() {
            Object left = parseAnd();
            while (matchKeyword("or")) {
                Object right = parseAnd();
                left = isTruthy(left) ? left : right;
            }
            return left;
        }

        Object parseAnd() {
            Object left = parseNot();
            while (matchKeyword("and")) {
                Object right = parseNot();
                left = isTruthy(left) ? right : left;
            }
            return left;
        }

        Object parseNot() {
            if (matchKeyword("not")) {
                return !isTruthy(parseNot());
            }
            return parseComparison();
        }

        Object parseComparison() {
            Object left = parseConcat();
            TokType t = peek().type();
            if (t == TokType.EQ || t == TokType.NEQ || t == TokType.LT || t == TokType.LTE || t == TokType.GT || t == TokType.GTE) {
                next();
                Object right = parseConcat();
                return switch (t) {
                    case EQ -> valuesEqual(left, right);
                    case NEQ -> !valuesEqual(left, right);
                    case LT -> compareValues(left, right) < 0;
                    case LTE -> compareValues(left, right) <= 0;
                    case GT -> compareValues(left, right) > 0;
                    case GTE -> compareValues(left, right) >= 0;
                    default -> false;
                };
            }
            if (matchKeyword("in")) {
                Object container = parseConcat();
                return containsValue(container, left);
            }
            if (peek().type() == TokType.IDENT && peek().text().equals("not")
                    && pos + 1 < tokens.size()
                    && tokens.get(pos + 1).type() == TokType.IDENT
                    && tokens.get(pos + 1).text().equals("in")) {
                pos += 2;
                Object container = parseConcat();
                return !containsValue(container, left);
            }
            return left;
        }

        Object parseConcat() {
            Object left = parseAdd();
            while (match(TokType.TILDE)) {
                Object right = parseAdd();
                left = (left == null ? "" : left.toString()) + (right == null ? "" : right.toString());
            }
            return left;
        }

        Object parseAdd() {
            Object left = parseMul();
            while (peek().type() == TokType.PLUS || peek().type() == TokType.MINUS) {
                TokType op = next().type();
                Object right = parseMul();
                if (op == TokType.PLUS) {
                    if (left instanceof String || right instanceof String) {
                        left = String.valueOf(left) + String.valueOf(right);
                    } else {
                        left = numericOp(left, right, TokType.PLUS);
                    }
                } else {
                    left = numericOp(left, right, TokType.MINUS);
                }
            }
            return left;
        }

        Object parseMul() {
            Object left = parseUnary();
            while (peek().type() == TokType.STAR || peek().type() == TokType.SLASH || peek().type() == TokType.PERCENT) {
                TokType op = next().type();
                Object right = parseUnary();
                left = numericOp(left, right, op);
            }
            return left;
        }

        Object parseUnary() {
            if (match(TokType.MINUS)) {
                Object v = parseUnary();
                double d = toDouble(v);
                if (v instanceof Integer || v instanceof Long) {
                    return -((Number) v).longValue();
                }
                return -d;
            }
            if (match(TokType.PLUS)) {
                return parseUnary();
            }
            return parsePostfix();
        }

        Object parsePostfix() {
            Object current = parsePrimary();
            while (true) {
                if (match(TokType.DOT)) {
                    if (peek().type() != TokType.IDENT) {
                        throw new JinjaException("Expected property name after '.'");
                    }
                    String prop = next().text();
                    current = getProperty(current, prop);
                } else if (match(TokType.LBRACKET)) {
                    Object index = parsePipe();
                    if (!match(TokType.RBRACKET)) {
                        throw new JinjaException("Expected ']'");
                    }
                    current = getIndex(current, index);
                } else {
                    break;
                }
            }
            return current;
        }

        Object parsePrimary() {
            Token tok = peek();
            if (tok.type() == TokType.NUMBER) {
                next();
                return tok.text().contains(".") ? Double.parseDouble(tok.text()) : Long.parseLong(tok.text());
            }
            if (tok.type() == TokType.STRING) {
                next();
                return tok.text();
            }
            if (tok.type() == TokType.LPAREN) {
                next();
                Object val = parsePipe();
                if (!match(TokType.RPAREN)) {
                    throw new JinjaException("Expected ')'");
                }
                return val;
            }
            if (tok.type() == TokType.LBRACKET) {
                next();
                List<Object> list = new ArrayList<>();
                if (peek().type() != TokType.RBRACKET) {
                    list.add(parsePipe());
                    while (match(TokType.COMMA)) {
                        list.add(parsePipe());
                    }
                }
                if (!match(TokType.RBRACKET)) {
                    throw new JinjaException("Expected ']'");
                }
                return list;
            }
            if (tok.type() == TokType.IDENT) {
                next();
                return switch (tok.text()) {
                    case "true", "True" -> Boolean.TRUE;
                    case "false", "False" -> Boolean.FALSE;
                    case "none", "None", "null" -> null;
                    default -> env.get(tok.text());
                };
            }
            throw new JinjaException("Unexpected token '" + tok.text() + "' in expression");
        }
    }

    static boolean isTruthy(Object value) {
        if (value == null) return false;
        if (value instanceof Boolean b) return b;
        if (value instanceof CharSequence cs) return !cs.isEmpty();
        if (value instanceof Number n) return n.doubleValue() != 0.0;
        if (value instanceof Collection<?> c) return !c.isEmpty();
        if (value instanceof Map<?, ?> m) return !m.isEmpty();
        if (value.getClass().isArray()) return Array.getLength(value) > 0;
        return true;
    }

    private static Object getProperty(Object target, String prop) {
        if (target == null) return null;
        if (target instanceof Map<?, ?> map) {
            return map.get(prop);
        }
        return null;
    }

    private static Object getIndex(Object target, Object index) {
        if (target == null || index == null) return null;
        if (target instanceof Map<?, ?> map) {
            return map.get(index);
        }
        if (target instanceof List<?> list && index instanceof Number n) {
            int idx = n.intValue();
            if (idx < 0) idx += list.size();
            return (idx >= 0 && idx < list.size()) ? list.get(idx) : null;
        }
        if (target.getClass().isArray() && index instanceof Number n) {
            int len = Array.getLength(target);
            int idx = n.intValue();
            if (idx < 0) idx += len;
            return (idx >= 0 && idx < len) ? Array.get(target, idx) : null;
        }
        return null;
    }

    private static boolean containsValue(Object container, Object item) {
        if (container == null) return false;
        if (container instanceof String s && item != null) {
            return s.contains(item.toString());
        }
        if (container instanceof Collection<?> c) {
            for (Object elem : c) {
                if (valuesEqual(elem, item)) return true;
            }
            return false;
        }
        if (container instanceof Map<?, ?> m) {
            return m.containsKey(item);
        }
        return false;
    }

    private static boolean valuesEqual(Object a, Object b) {
        if (a == b) return true;
        if (a == null || b == null) return false;
        if (a instanceof Number na && b instanceof Number nb) {
            return Double.compare(na.doubleValue(), nb.doubleValue()) == 0;
        }
        return Objects.equals(a, b);
    }

    @SuppressWarnings("unchecked")
    private static int compareValues(Object a, Object b) {
        if (a instanceof Number na && b instanceof Number nb) {
            return Double.compare(na.doubleValue(), nb.doubleValue());
        }
        if (a instanceof Comparable<?> ca && b != null && a.getClass().isInstance(b)) {
            return ((Comparable<Object>) ca).compareTo(b);
        }
        throw new JinjaException("Cannot compare values: " + a + " and " + b);
    }

    private static Number numericOp(Object left, Object right, TokType op) {
        double a = toDouble(left);
        double b = toDouble(right);
        if ((op == TokType.SLASH || op == TokType.PERCENT) && b == 0.0) {
            throw new JinjaException("Division by zero in Jinja expression");
        }
        boolean bothIntegral = isIntegral(left) && isIntegral(right);
        return switch (op) {
            case PLUS -> bothIntegral ? ((Number) left).longValue() + ((Number) right).longValue() : a + b;
            case MINUS -> bothIntegral ? ((Number) left).longValue() - ((Number) right).longValue() : a - b;
            case STAR -> bothIntegral ? ((Number) left).longValue() * ((Number) right).longValue() : a * b;
            case SLASH -> a / b;
            case PERCENT -> bothIntegral ? ((Number) left).longValue() % ((Number) right).longValue() : a % b;
            default -> throw new JinjaException("Unsupported operator: " + op);
        };
    }

    private static boolean isIntegral(Object v) {
        return v instanceof Integer || v instanceof Long || v instanceof Short || v instanceof Byte;
    }

    private static double toDouble(Object v) {
        if (v instanceof Number n) return n.doubleValue();
        throw new JinjaException("Expected numeric value but got: " + v);
    }
}
