package com.msp.dsl.sqltpl;

import java.lang.reflect.Array;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * Internal boolean expression evaluator for {@code <if test="...">} conditions.
 */
final class SqlTestExpr {

    private SqlTestExpr() {
    }

    enum Type {
        IDENT, NUMBER, STRING,
        DOT, LPAREN, RPAREN,
        EQ, NEQ, LT, LTE, GT, GTE,
        AND, OR, NOT,
        EOF
    }

    record Token(Type type, String text) {
    }

    static boolean evaluate(String expr, Map<String, Object> env) {
        List<Token> tokens = tokenize(expr);
        Parser p = new Parser(tokens, env);
        Object val = p.parseOr();
        if (p.peek().type() != Type.EOF) {
            throw new SqlTemplateException("Unexpected token '" + p.peek().text() + "' in test expression: " + expr);
        }
        return isTruthy(val);
    }

    static Object resolvePath(String path, Map<String, Object> env) {
        if (path == null || path.isEmpty()) return null;
        String[] parts = path.split("\\.");
        Object cur = env;
        for (String part : parts) {
            if (cur instanceof Map<?, ?> map) {
                cur = map.get(part);
            } else {
                return null;
            }
        }
        return cur;
    }

    private static List<Token> tokenize(String expr) {
        List<Token> out = new ArrayList<>();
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
                        sb.append(expr.charAt(i++));
                    } else if (ch == quote) {
                        closed = true;
                        break;
                    } else {
                        sb.append(ch);
                    }
                }
                if (!closed) {
                    throw new SqlTemplateException("Unterminated string literal in test expression: " + expr);
                }
                out.add(new Token(Type.STRING, sb.toString()));
                continue;
            }
            if (Character.isDigit(c) || (c == '-' && i + 1 < len && Character.isDigit(expr.charAt(i + 1)))) {
                int start = i++;
                while (i < len && (Character.isDigit(expr.charAt(i)) || expr.charAt(i) == '.')) {
                    i++;
                }
                out.add(new Token(Type.NUMBER, expr.substring(start, i)));
                continue;
            }
            if (Character.isLetter(c) || c == '_') {
                int start = i;
                while (i < len && (Character.isLetterOrDigit(expr.charAt(i)) || expr.charAt(i) == '_')) {
                    i++;
                }
                String word = expr.substring(start, i);
                switch (word) {
                    case "and", "AND" -> out.add(new Token(Type.AND, word));
                    case "or", "OR" -> out.add(new Token(Type.OR, word));
                    case "not", "NOT" -> out.add(new Token(Type.NOT, word));
                    default -> out.add(new Token(Type.IDENT, word));
                }
                continue;
            }
            if (i + 1 < len) {
                String two = expr.substring(i, i + 2);
                switch (two) {
                    case "==" -> { out.add(new Token(Type.EQ, two)); i += 2; continue; }
                    case "!=" -> { out.add(new Token(Type.NEQ, two)); i += 2; continue; }
                    case "<=" -> { out.add(new Token(Type.LTE, two)); i += 2; continue; }
                    case ">=" -> { out.add(new Token(Type.GTE, two)); i += 2; continue; }
                    case "&&" -> { out.add(new Token(Type.AND, two)); i += 2; continue; }
                    case "||" -> { out.add(new Token(Type.OR, two)); i += 2; continue; }
                }
            }
            switch (c) {
                case '.' -> out.add(new Token(Type.DOT, "."));
                case '(' -> out.add(new Token(Type.LPAREN, "("));
                case ')' -> out.add(new Token(Type.RPAREN, ")"));
                case '<' -> out.add(new Token(Type.LT, "<"));
                case '>' -> out.add(new Token(Type.GT, ">"));
                case '!' -> out.add(new Token(Type.NOT, "!"));
                default -> throw new SqlTemplateException("Unexpected char '" + c + "' in test expression: " + expr);
            }
            i++;
        }
        out.add(new Token(Type.EOF, ""));
        return out;
    }

    private static final class Parser {
        private final List<Token> tokens;
        private final Map<String, Object> env;
        private int pos = 0;

        Parser(List<Token> tokens, Map<String, Object> env) {
            this.tokens = tokens;
            this.env = env;
        }

        Token peek() {
            return tokens.get(pos);
        }

        Token next() {
            return tokens.get(pos++);
        }

        boolean match(Type t) {
            if (peek().type() == t) {
                pos++;
                return true;
            }
            return false;
        }

        Object parseOr() {
            Object left = parseAnd();
            while (match(Type.OR)) {
                Object right = parseAnd();
                left = isTruthy(left) || isTruthy(right);
            }
            return left;
        }

        Object parseAnd() {
            Object left = parseNot();
            while (match(Type.AND)) {
                Object right = parseNot();
                left = isTruthy(left) && isTruthy(right);
            }
            return left;
        }

        Object parseNot() {
            if (match(Type.NOT)) {
                return !isTruthy(parseNot());
            }
            return parseComparison();
        }

        Object parseComparison() {
            Object left = parsePrimary();
            Type t = peek().type();
            if (t == Type.EQ || t == Type.NEQ || t == Type.LT || t == Type.LTE || t == Type.GT || t == Type.GTE) {
                next();
                Object right = parsePrimary();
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
            return left;
        }

        Object parsePrimary() {
            Token tok = peek();
            if (tok.type() == Type.LPAREN) {
                next();
                Object val = parseOr();
                if (!match(Type.RPAREN)) {
                    throw new SqlTemplateException("Expected ')' in test expression");
                }
                return val;
            }
            if (tok.type() == Type.STRING) {
                next();
                return tok.text();
            }
            if (tok.type() == Type.NUMBER) {
                next();
                return tok.text().contains(".") ? Double.parseDouble(tok.text()) : Long.parseLong(tok.text());
            }
            if (tok.type() == Type.IDENT) {
                next();
                String word = tok.text();
                if (word.equals("null")) return null;
                if (word.equals("true")) return Boolean.TRUE;
                if (word.equals("false")) return Boolean.FALSE;

                StringBuilder path = new StringBuilder(word);
                while (match(Type.DOT)) {
                    if (peek().type() != Type.IDENT) {
                        throw new SqlTemplateException("Expected property name after '.'");
                    }
                    path.append('.').append(next().text());
                }
                return resolvePath(path.toString(), env);
            }
            throw new SqlTemplateException("Unexpected token '" + tok.text() + "' in test expression");
        }
    }

    private static boolean isTruthy(Object value) {
        if (value == null) return false;
        if (value instanceof Boolean b) return b;
        if (value instanceof CharSequence cs) return !cs.isEmpty();
        if (value instanceof Number n) return n.doubleValue() != 0.0;
        if (value instanceof Collection<?> c) return !c.isEmpty();
        if (value instanceof Map<?, ?> m) return !m.isEmpty();
        if (value.getClass().isArray()) return Array.getLength(value) > 0;
        return true;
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
        if (a == null || b == null) {
            throw new SqlTemplateException("Cannot order-compare null value in test expression");
        }
        if (a instanceof Number na && b instanceof Number nb) {
            return Double.compare(na.doubleValue(), nb.doubleValue());
        }
        if (a instanceof Comparable<?> ca && a.getClass().isInstance(b)) {
            return ((Comparable<Object>) ca).compareTo(b);
        }
        throw new SqlTemplateException("Cannot compare " + a + " and " + b);
    }
}
