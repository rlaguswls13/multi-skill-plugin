package com.msp.dsl.jqlite;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * jq-lite pipe filter engine over nested {@link Map} / {@link List} structures in pure Java 21.
 *
 * <p>Supports streaming pipe composition ({@code |}), comma ({@code ,}), identity ({@code .}),
 * field navigation ({@code .items}), array/object iteration ({@code .[]}, {@code .items[]}),
 * indexing ({@code .[0]}, {@code .[-1]}), {@code select(cond)}, {@code keys}, {@code length},
 * {@code map(expr)}, array/object construction ({@code [...]}, {@code {...}}), comparisons,
 * boolean logic ({@code and}, {@code or}, {@code not}), and arithmetic.</p>
 */
public final class JqLiteEngine {

    private JqLiteEngine() {
    }

    public static JqFilter compile(String filter) {
        if (filter == null || filter.isBlank()) {
            throw new JqException("jq filter must not be null or blank");
        }
        List<Token> tokens = tokenize(filter);
        Parser parser = new Parser(tokens);
        Node root = parser.parse();
        return new JqFilter(filter, root);
    }

    public static List<Object> eval(String filter, Object input) {
        return compile(filter).apply(input);
    }

    public static Object evalSingle(String filter, Object input) {
        List<Object> results = eval(filter, input);
        if (results.isEmpty()) {
            return null;
        }
        if (results.size() > 1) {
            throw new JqException("Expected single output from filter '" + filter + "', got " + results.size());
        }
        return results.get(0);
    }

    // ==================== AST ====================

    sealed interface Node permits
            IdentityNode, LiteralNode, PipeNode, CommaNode,
            FieldNode, IterateNode, IndexNode,
            ArrayConstructNode, ObjectConstructNode,
            BinaryNode, NotNode, BuiltinNode, SelectNode, MapNode {
    }

    record IdentityNode() implements Node {}
    record LiteralNode(Object value) implements Node {}
    record PipeNode(Node left, Node right) implements Node {}
    record CommaNode(Node left, Node right) implements Node {}
    record FieldNode(Node target, String name, boolean optional) implements Node {}
    record IterateNode(Node target, boolean optional) implements Node {}
    record IndexNode(Node target, int index, boolean optional) implements Node {}
    record ArrayConstructNode(Node inner) implements Node {}
    record ObjectConstructNode(Map<String, Node> entries) implements Node {}
    record BinaryNode(String op, Node left, Node right) implements Node {}
    record NotNode(Node operand) implements Node {}
    record BuiltinNode(String name) implements Node {}
    record SelectNode(Node condition) implements Node {}
    record MapNode(Node expr) implements Node {}

    // ==================== Evaluator ====================

    static List<Object> evalNode(Node node, Object input) {
        if (node instanceof IdentityNode) {
            return singletonWithNull(input);
        }
        if (node instanceof LiteralNode lit) {
            return singletonWithNull(lit.value());
        }
        if (node instanceof PipeNode pipe) {
            List<Object> leftStream = evalNode(pipe.left(), input);
            List<Object> out = new ArrayList<>();
            for (Object item : leftStream) {
                out.addAll(evalNode(pipe.right(), item));
            }
            return Collections.unmodifiableList(out);
        }
        if (node instanceof CommaNode comma) {
            List<Object> out = new ArrayList<>();
            out.addAll(evalNode(comma.left(), input));
            out.addAll(evalNode(comma.right(), input));
            return Collections.unmodifiableList(out);
        }
        if (node instanceof FieldNode field) {
            List<Object> targets = evalNode(field.target(), input);
            List<Object> out = new ArrayList<>(targets.size());
            for (Object t : targets) {
                if (t == null) {
                    out.add(null);
                } else if (t instanceof Map<?, ?> map) {
                    out.add(map.get(field.name()));
                } else if (!field.optional()) {
                    throw new JqException("Cannot index " + t.getClass().getSimpleName() + " with string '" + field.name() + "'");
                }
            }
            return Collections.unmodifiableList(out);
        }
        if (node instanceof IterateNode iter) {
            List<Object> targets = evalNode(iter.target(), input);
            List<Object> out = new ArrayList<>();
            for (Object t : targets) {
                if (t instanceof List<?> list) {
                    out.addAll(list);
                } else if (t instanceof Map<?, ?> map) {
                    out.addAll(map.values());
                } else if (!iter.optional()) {
                    throw new JqException("Cannot iterate over " + (t == null ? "null" : t.getClass().getSimpleName()));
                }
            }
            return Collections.unmodifiableList(out);
        }
        if (node instanceof IndexNode idx) {
            List<Object> targets = evalNode(idx.target(), input);
            List<Object> out = new ArrayList<>(targets.size());
            for (Object t : targets) {
                if (t == null) {
                    out.add(null);
                } else if (t instanceof List<?> list) {
                    int i = idx.index() < 0 ? list.size() + idx.index() : idx.index();
                    out.add(i >= 0 && i < list.size() ? list.get(i) : null);
                } else if (!idx.optional()) {
                    throw new JqException("Cannot index " + t.getClass().getSimpleName() + " with number " + idx.index());
                }
            }
            return Collections.unmodifiableList(out);
        }
        if (node instanceof ArrayConstructNode arr) {
            List<Object> collected = arr.inner() == null ? List.of() : evalNode(arr.inner(), input);
            return List.of(Collections.unmodifiableList(new ArrayList<>(collected)));
        }
        if (node instanceof ObjectConstructNode obj) {
            Map<String, Object> result = new LinkedHashMap<>();
            for (Map.Entry<String, Node> entry : obj.entries().entrySet()) {
                List<Object> vals = evalNode(entry.getValue(), input);
                result.put(entry.getKey(), vals.isEmpty() ? null : vals.get(0));
            }
            return List.of(Collections.unmodifiableMap(result));
        }
        if (node instanceof SelectNode sel) {
            List<Object> condVals = evalNode(sel.condition(), input);
            boolean pass = !condVals.isEmpty() && isTruthy(condVals.get(0));
            return pass ? singletonWithNull(input) : List.of();
        }
        if (node instanceof MapNode mapNode) {
            if (input instanceof List<?> list) {
                List<Object> out = new ArrayList<>();
                for (Object elem : list) {
                    out.addAll(evalNode(mapNode.expr(), elem));
                }
                return List.of(Collections.unmodifiableList(out));
            }
            if (input instanceof Map<?, ?> map) {
                List<Object> out = new ArrayList<>();
                for (Object val : map.values()) {
                    out.addAll(evalNode(mapNode.expr(), val));
                }
                return List.of(Collections.unmodifiableList(out));
            }
            throw new JqException("map() requires array or object input, got: " +
                    (input == null ? "null" : input.getClass().getSimpleName()));
        }
        if (node instanceof BuiltinNode builtin) {
            return evalBuiltin(builtin.name(), input);
        }
        if (node instanceof NotNode not) {
            List<Object> vals = evalNode(not.operand(), input);
            List<Object> out = new ArrayList<>(vals.size());
            for (Object v : vals) {
                out.add(!isTruthy(v));
            }
            return Collections.unmodifiableList(out);
        }
        if (node instanceof BinaryNode bin) {
            List<Object> lefts = evalNode(bin.left(), input);
            List<Object> rights = evalNode(bin.right(), input);
            List<Object> out = new ArrayList<>();
            for (Object l : lefts) {
                for (Object r : rights) {
                    out.add(evalBinary(bin.op(), l, r));
                }
            }
            return Collections.unmodifiableList(out);
        }
        throw new JqException("Unsupported AST node: " + node);
    }

    private static List<Object> evalBuiltin(String name, Object input) {
        return switch (name) {
            case "keys" -> {
                if (input instanceof Map<?, ?> map) {
                    List<String> sorted = new ArrayList<>();
                    for (Object k : map.keySet()) {
                        sorted.add(String.valueOf(k));
                    }
                    Collections.sort(sorted);
                    yield List.of(Collections.unmodifiableList(sorted));
                }
                if (input instanceof List<?> list) {
                    List<Integer> indices = new ArrayList<>(list.size());
                    for (int i = 0; i < list.size(); i++) {
                        indices.add(i);
                    }
                    yield List.of(Collections.unmodifiableList(indices));
                }
                throw new JqException("keys requires object or array input");
            }
            case "length" -> {
                if (input == null) yield List.of(0);
                if (input instanceof List<?> list) yield List.of(list.size());
                if (input instanceof Map<?, ?> map) yield List.of(map.size());
                if (input instanceof String s) yield List.of(s.length());
                if (input instanceof Number n) yield List.of(Math.abs(n.doubleValue()));
                throw new JqException("length unsupported for type: " + input.getClass().getSimpleName());
            }
            case "values" -> isTruthy(input) || input instanceof Boolean || input instanceof Number
                    ? (input == null ? List.of() : List.of(input))
                    : List.of();
            case "not" -> List.of(!isTruthy(input));
            case "first" -> {
                if (input instanceof List<?> list) {
                    yield list.isEmpty() ? singletonWithNull(null) : singletonWithNull(list.get(0));
                }
                throw new JqException("first requires array input");
            }
            case "last" -> {
                if (input instanceof List<?> list) {
                    yield list.isEmpty() ? singletonWithNull(null) : singletonWithNull(list.get(list.size() - 1));
                }
                throw new JqException("last requires array input");
            }
            case "reverse" -> {
                if (input instanceof List<?> list) {
                    List<Object> copy = new ArrayList<>(list);
                    Collections.reverse(copy);
                    yield List.of(Collections.unmodifiableList(copy));
                }
                throw new JqException("reverse requires array input");
            }
            case "unique" -> {
                if (input instanceof List<?> list) {
                    yield List.of(Collections.unmodifiableList(new ArrayList<>(new LinkedHashSet<>(list))));
                }
                throw new JqException("unique requires array input");
            }
            case "type" -> {
                String t = input == null ? "null"
                        : input instanceof Boolean ? "boolean"
                        : input instanceof Number ? "number"
                        : input instanceof String ? "string"
                        : input instanceof List<?> ? "array"
                        : input instanceof Map<?, ?> ? "object"
                        : input.getClass().getSimpleName();
                yield List.of(t);
            }
            default -> throw new JqException("Unknown jq builtin: " + name);
        };
    }

    private static Object evalBinary(String op, Object left, Object right) {
        return switch (op) {
            case "==" -> areEqual(left, right);
            case "!=" -> !areEqual(left, right);
            case "<" -> compareValues(left, right) < 0;
            case "<=" -> compareValues(left, right) <= 0;
            case ">" -> compareValues(left, right) > 0;
            case ">=" -> compareValues(left, right) >= 0;
            case "and" -> isTruthy(left) && isTruthy(right);
            case "or" -> isTruthy(left) || isTruthy(right);
            case "+" -> evalAdd(left, right);
            case "-" -> evalNum(left, right, "-");
            case "*" -> evalNum(left, right, "*");
            case "/" -> evalNum(left, right, "/");
            default -> throw new JqException("Unsupported binary operator: " + op);
        };
    }

    private static Object evalAdd(Object left, Object right) {
        if (left == null) return right;
        if (right == null) return left;
        if (left instanceof String ls && right instanceof String rs) return ls + rs;
        if (left instanceof List<?> ll && right instanceof List<?> rl) {
            List<Object> merged = new ArrayList<>(ll.size() + rl.size());
            merged.addAll(ll);
            merged.addAll(rl);
            return Collections.unmodifiableList(merged);
        }
        return evalNum(left, right, "+");
    }

    private static Object evalNum(Object left, Object right, String op) {
        if (!(left instanceof Number ln) || !(right instanceof Number rn)) {
            throw new JqException("Operator '" + op + "' requires numeric operands");
        }
        boolean integral = isIntegral(ln) && isIntegral(rn);
        if (integral) {
            long a = ln.longValue();
            long b = rn.longValue();
            return switch (op) {
                case "+" -> a + b;
                case "-" -> a - b;
                case "*" -> a * b;
                case "/" -> {
                    if (b == 0) throw new JqException("Division by zero");
                    yield (a % b == 0) ? (Object) (a / b) : (double) a / (double) b;
                }
                default -> throw new JqException("Unknown op: " + op);
            };
        }
        double a = ln.doubleValue();
        double b = rn.doubleValue();
        return switch (op) {
            case "+" -> a + b;
            case "-" -> a - b;
            case "*" -> a * b;
            case "/" -> {
                if (b == 0.0) throw new JqException("Division by zero");
                yield a / b;
            }
            default -> throw new JqException("Unknown op: " + op);
        };
    }

    private static boolean isIntegral(Number n) {
        return n instanceof Byte || n instanceof Short || n instanceof Integer || n instanceof Long;
    }

    private static boolean areEqual(Object a, Object b) {
        if (a == b) return true;
        if (a == null || b == null) return false;
        if (a instanceof Number na && b instanceof Number nb) {
            return Double.compare(na.doubleValue(), nb.doubleValue()) == 0;
        }
        return Objects.equals(a, b);
    }

    private static int compareValues(Object a, Object b) {
        if (a instanceof Number na && b instanceof Number nb) {
            return Double.compare(na.doubleValue(), nb.doubleValue());
        }
        if (a instanceof String sa && b instanceof String sb) {
            return sa.compareTo(sb);
        }
        throw new JqException("Cannot compare " +
                (a == null ? "null" : a.getClass().getSimpleName()) + " and " +
                (b == null ? "null" : b.getClass().getSimpleName()));
    }

    private static boolean isTruthy(Object val) {
        return val != null && !Boolean.FALSE.equals(val);
    }

    private static List<Object> singletonWithNull(Object val) {
        List<Object> list = new ArrayList<>(1);
        list.add(val);
        return Collections.unmodifiableList(list);
    }

    // ==================== Lexer ====================

    enum TokenType {
        IDENT, NUMBER, STRING, BOOL, NULL,
        DOT, PIPE, COMMA, COLON, QUESTION,
        LPAREN, RPAREN, LBRACKET, RBRACKET, LBRACE, RBRACE,
        EQ, NEQ, LT, LTE, GT, GTE,
        AND, OR, NOT,
        PLUS, MINUS, STAR, SLASH,
        EOF
    }

    record Token(TokenType type, String text, Object value) {}

    private static List<Token> tokenize(String src) {
        List<Token> tokens = new ArrayList<>();
        int n = src.length();
        int i = 0;

        while (i < n) {
            char c = src.charAt(i);
            if (Character.isWhitespace(c)) {
                i++;
                continue;
            }
            if (c == '"' || c == '\'') {
                char quote = c;
                i++;
                StringBuilder sb = new StringBuilder();
                boolean closed = false;
                while (i < n) {
                    char ch = src.charAt(i++);
                    if (ch == '\\' && i < n) {
                        sb.append(src.charAt(i++));
                    } else if (ch == quote) {
                        closed = true;
                        break;
                    } else {
                        sb.append(ch);
                    }
                }
                if (!closed) {
                    throw new JqException("Unterminated string literal");
                }
                tokens.add(new Token(TokenType.STRING, sb.toString(), sb.toString()));
                continue;
            }
            if (Character.isDigit(c)) {
                int start = i;
                boolean isFloat = false;
                while (i < n && Character.isDigit(src.charAt(i))) i++;
                if (i < n && src.charAt(i) == '.' && i + 1 < n && Character.isDigit(src.charAt(i + 1))) {
                    isFloat = true;
                    i++;
                    while (i < n && Character.isDigit(src.charAt(i))) i++;
                }
                String raw = src.substring(start, i);
                Object num = isFloat ? (Object) Double.valueOf(raw) : (Object) Long.valueOf(raw);
                tokens.add(new Token(TokenType.NUMBER, raw, num));
                continue;
            }
            if (Character.isLetter(c) || c == '_') {
                int start = i;
                while (i < n && (Character.isLetterOrDigit(src.charAt(i)) || src.charAt(i) == '_')) i++;
                String word = src.substring(start, i);
                switch (word) {
                    case "true" -> tokens.add(new Token(TokenType.BOOL, word, Boolean.TRUE));
                    case "false" -> tokens.add(new Token(TokenType.BOOL, word, Boolean.FALSE));
                    case "null" -> tokens.add(new Token(TokenType.NULL, word, null));
                    case "and" -> tokens.add(new Token(TokenType.AND, word, null));
                    case "or" -> tokens.add(new Token(TokenType.OR, word, null));
                    case "not" -> tokens.add(new Token(TokenType.NOT, word, null));
                    default -> tokens.add(new Token(TokenType.IDENT, word, word));
                }
                continue;
            }
            if (i + 1 < n) {
                String two = src.substring(i, i + 2);
                TokenType twoType = switch (two) {
                    case "==" -> TokenType.EQ;
                    case "!=" -> TokenType.NEQ;
                    case "<=" -> TokenType.LTE;
                    case ">=" -> TokenType.GTE;
                    default -> null;
                };
                if (twoType != null) {
                    tokens.add(new Token(twoType, two, null));
                    i += 2;
                    continue;
                }
            }
            TokenType single = switch (c) {
                case '.' -> TokenType.DOT;
                case '|' -> TokenType.PIPE;
                case ',' -> TokenType.COMMA;
                case ':' -> TokenType.COLON;
                case '?' -> TokenType.QUESTION;
                case '(' -> TokenType.LPAREN;
                case ')' -> TokenType.RPAREN;
                case '[' -> TokenType.LBRACKET;
                case ']' -> TokenType.RBRACKET;
                case '{' -> TokenType.LBRACE;
                case '}' -> TokenType.RBRACE;
                case '<' -> TokenType.LT;
                case '>' -> TokenType.GT;
                case '+' -> TokenType.PLUS;
                case '-' -> TokenType.MINUS;
                case '*' -> TokenType.STAR;
                case '/' -> TokenType.SLASH;
                default -> throw new JqException("Unexpected character '" + c + "' at index " + i);
            };
            tokens.add(new Token(single, String.valueOf(c), null));
            i++;
        }
        tokens.add(new Token(TokenType.EOF, "", null));
        return tokens;
    }

    // ==================== Parser ====================

    private static final class Parser {
        private final List<Token> tokens;
        private int pos = 0;

        Parser(List<Token> tokens) {
            this.tokens = tokens;
        }

        Node parse() {
            Node expr = parsePipe();
            if (peek().type() != TokenType.EOF) {
                throw new JqException("Unexpected trailing token: " + peek().text());
            }
            return expr;
        }

        private Node parsePipe() {
            Node left = parseComma();
            while (match(TokenType.PIPE)) {
                left = new PipeNode(left, parseComma());
            }
            return left;
        }

        private Node parseComma() {
            Node left = parseOr();
            while (match(TokenType.COMMA)) {
                left = new CommaNode(left, parseOr());
            }
            return left;
        }

        private Node parseOr() {
            Node left = parseAnd();
            while (match(TokenType.OR)) {
                left = new BinaryNode("or", left, parseAnd());
            }
            return left;
        }

        private Node parseAnd() {
            Node left = parseComparison();
            while (match(TokenType.AND)) {
                left = new BinaryNode("and", left, parseComparison());
            }
            return left;
        }

        private Node parseComparison() {
            Node left = parseAdditive();
            TokenType t = peek().type();
            if (t == TokenType.EQ || t == TokenType.NEQ || t == TokenType.LT ||
                    t == TokenType.LTE || t == TokenType.GT || t == TokenType.GTE) {
                String op = advance().text();
                return new BinaryNode(op, left, parseAdditive());
            }
            return left;
        }

        private Node parseAdditive() {
            Node left = parseMultiplicative();
            while (peek().type() == TokenType.PLUS || peek().type() == TokenType.MINUS) {
                String op = advance().text();
                left = new BinaryNode(op, left, parseMultiplicative());
            }
            return left;
        }

        private Node parseMultiplicative() {
            Node left = parsePostfix();
            while (peek().type() == TokenType.STAR || peek().type() == TokenType.SLASH) {
                String op = advance().text();
                left = new BinaryNode(op, left, parsePostfix());
            }
            return left;
        }

        private Node parsePostfix() {
            Node expr = parsePrimary();
            while (true) {
                if (match(TokenType.DOT)) {
                    Token name = peek();
                    if (name.type() == TokenType.IDENT || name.type() == TokenType.STRING) {
                        advance();
                        boolean opt = match(TokenType.QUESTION);
                        expr = new FieldNode(expr, name.text(), opt);
                    } else {
                        throw new JqException("Expected field name after '.', found: " + name.text());
                    }
                } else if (match(TokenType.LBRACKET)) {
                    if (match(TokenType.RBRACKET)) {
                        boolean opt = match(TokenType.QUESTION);
                        expr = new IterateNode(expr, opt);
                    } else {
                        boolean neg = match(TokenType.MINUS);
                        Token num = expect(TokenType.NUMBER, "Expected array index inside '[...]'");
                        int idx = Math.toIntExact(((Number) num.value()).longValue());
                        if (neg) idx = -idx;
                        expect(TokenType.RBRACKET, "Expected ']' after index");
                        boolean opt = match(TokenType.QUESTION);
                        expr = new IndexNode(expr, idx, opt);
                    }
                } else {
                    break;
                }
            }
            return expr;
        }

        private Node parsePrimary() {
            Token t = peek();
            return switch (t.type()) {
                case DOT -> {
                    advance();
                    if (peek().type() == TokenType.IDENT || peek().type() == TokenType.STRING) {
                        String field = advance().text();
                        boolean opt = match(TokenType.QUESTION);
                        yield new FieldNode(new IdentityNode(), field, opt);
                    }
                    yield new IdentityNode();
                }
                case NUMBER, STRING, BOOL, NULL -> {
                    advance();
                    yield new LiteralNode(t.value());
                }
                case MINUS -> {
                    advance();
                    Token num = expect(TokenType.NUMBER, "Expected number after '-'");
                    Number n = (Number) num.value();
                    Object neg = isIntegral(n) ? (Object) Long.valueOf(-n.longValue()) : (Object) Double.valueOf(-n.doubleValue());
                    yield new LiteralNode(neg);
                }
                case NOT -> {
                    advance();
                    yield new BuiltinNode("not");
                }
                case IDENT -> {
                    advance();
                    String name = t.text();
                    if ("select".equals(name)) {
                        expect(TokenType.LPAREN, "Expected '(' after select");
                        Node cond = parsePipe();
                        expect(TokenType.RPAREN, "Expected ')' after select condition");
                        yield new SelectNode(cond);
                    }
                    if ("map".equals(name)) {
                        expect(TokenType.LPAREN, "Expected '(' after map");
                        Node inner = parsePipe();
                        expect(TokenType.RPAREN, "Expected ')' after map expression");
                        yield new MapNode(inner);
                    }
                    yield new BuiltinNode(name);
                }
                case LPAREN -> {
                    advance();
                    Node inner = parsePipe();
                    expect(TokenType.RPAREN, "Expected ')'");
                    yield inner;
                }
                case LBRACKET -> {
                    advance();
                    if (match(TokenType.RBRACKET)) {
                        yield new ArrayConstructNode(null);
                    }
                    Node inner = parsePipe();
                    expect(TokenType.RBRACKET, "Expected ']'");
                    yield new ArrayConstructNode(inner);
                }
                case LBRACE -> {
                    advance();
                    Map<String, Node> entries = new LinkedHashMap<>();
                    if (peek().type() != TokenType.RBRACE) {
                        do {
                            Token key = peek();
                            if (key.type() != TokenType.IDENT && key.type() != TokenType.STRING) {
                                throw new JqException("Expected key in object construction, found: " + key.text());
                            }
                            advance();
                            if (match(TokenType.COLON)) {
                                Node val = parseOr();
                                entries.put(key.text(), val);
                            } else {
                                // Shorthand {name} == {name: .name}
                                entries.put(key.text(), new FieldNode(new IdentityNode(), key.text(), false));
                            }
                        } while (match(TokenType.COMMA));
                    }
                    expect(TokenType.RBRACE, "Expected '}'");
                    yield new ObjectConstructNode(entries);
                }
                default -> throw new JqException("Unexpected token: " + t.text());
            };
        }

        private Token peek() {
            return tokens.get(pos);
        }

        private Token advance() {
            return tokens.get(pos++);
        }

        private boolean match(TokenType type) {
            if (peek().type() == type) {
                pos++;
                return true;
            }
            return false;
        }

        private Token expect(TokenType type, String msg) {
            if (peek().type() != type) {
                throw new JqException(msg + " (found '" + peek().text() + "')");
            }
            return advance();
        }
    }
}
