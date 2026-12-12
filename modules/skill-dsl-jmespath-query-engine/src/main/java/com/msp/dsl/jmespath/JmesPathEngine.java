package com.msp.dsl.jmespath;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * JMESPath-lite JSON query engine over nested {@link Map} / {@link List} structures in pure Java 21.
 *
 * <p>Supports dotted sub-expressions, indexing &amp; slicing, wildcard projections
 * ({@code items[*].name}, {@code *.name}), flatten ({@code []}), filter projections
 * ({@code items[?price > 10].name}), pipes ({@code |}), multi-select hashes
 * ({@code {name: name, cost: price}}), multi-select lists, {@code @}, expression references
 * ({@code &price}), and built-in functions ({@code length}, {@code sort_by}, {@code keys},
 * {@code values}, {@code reverse}, {@code contains}, {@code not_null}).</p>
 */
public final class JmesPathEngine {

    private JmesPathEngine() {
    }

    public static JmesPathExpression compile(String query) {
        if (query == null || query.isBlank()) {
            throw new JmesPathException("JMESPath query must not be null or blank");
        }
        List<Token> tokens = tokenize(query);
        Parser parser = new Parser(tokens);
        Node root = parser.parse();
        return new JmesPathExpression(query, root);
    }

    public static Object search(String query, Object data) {
        return compile(query).search(data);
    }

    // ==================== AST ====================

    sealed interface Node permits
            CurrentNode, FieldNode, LiteralNode, ExprRefNode,
            SubExprNode, PipeNode, IndexNode, SliceNode,
            ListProjectionNode, ObjectProjectionNode, FlattenProjectionNode, FilterProjectionNode,
            MultiSelectHashNode, MultiSelectListNode,
            CompareNode, LogicalNode, NotNode, FunctionCallNode {
    }

    record CurrentNode() implements Node {}
    record FieldNode(String name) implements Node {}
    record LiteralNode(Object value) implements Node {}
    record ExprRefNode(Node expr) implements Node {}
    record SubExprNode(Node left, Node right) implements Node {}
    record PipeNode(Node left, Node right) implements Node {}
    record IndexNode(Node target, int index) implements Node {}
    record SliceNode(Node target, Integer start, Integer end) implements Node {}
    record ListProjectionNode(Node target, Node right) implements Node {}
    record ObjectProjectionNode(Node target, Node right) implements Node {}
    record FlattenProjectionNode(Node target, Node right) implements Node {}
    record FilterProjectionNode(Node target, Node condition, Node right) implements Node {}
    record MultiSelectHashNode(Map<String, Node> entries) implements Node {}
    record MultiSelectListNode(List<Node> elements) implements Node {}
    record CompareNode(String op, Node left, Node right) implements Node {}
    record LogicalNode(String op, Node left, Node right) implements Node {}
    record NotNode(Node operand) implements Node {}
    record FunctionCallNode(String name, List<Node> args) implements Node {}

    // ==================== Evaluator ====================

    static Object evalNode(Node node, Object current) {
        if (node instanceof CurrentNode) {
            return current;
        }
        if (node instanceof LiteralNode lit) {
            return lit.value();
        }
        if (node instanceof ExprRefNode ref) {
            return ref;
        }
        if (node instanceof FieldNode field) {
            if (current instanceof Map<?, ?> map) {
                return map.get(field.name());
            }
            return null;
        }
        if (node instanceof SubExprNode sub) {
            Object left = evalNode(sub.left(), current);
            if (left == null) {
                return null;
            }
            return evalNode(sub.right(), left);
        }
        if (node instanceof PipeNode pipe) {
            Object left = evalNode(pipe.left(), current);
            return evalNode(pipe.right(), left);
        }
        if (node instanceof IndexNode idx) {
            Object target = idx.target() == null ? current : evalNode(idx.target(), current);
            if (target instanceof List<?> list) {
                int i = idx.index() < 0 ? list.size() + idx.index() : idx.index();
                if (i >= 0 && i < list.size()) {
                    return list.get(i);
                }
            }
            return null;
        }
        if (node instanceof SliceNode slice) {
            Object target = slice.target() == null ? current : evalNode(slice.target(), current);
            if (!(target instanceof List<?> list)) {
                return null;
            }
            int size = list.size();
            int start = slice.start() == null ? 0 : normalizeSliceBound(slice.start(), size);
            int end = slice.end() == null ? size : normalizeSliceBound(slice.end(), size);
            if (start >= end) {
                return List.of();
            }
            return Collections.unmodifiableList(new ArrayList<>(list.subList(start, end)));
        }
        if (node instanceof ListProjectionNode proj) {
            Object target = proj.target() == null ? current : evalNode(proj.target(), current);
            if (!(target instanceof List<?> list)) {
                return null;
            }
            return projectList(list, proj.right());
        }
        if (node instanceof ObjectProjectionNode proj) {
            Object target = proj.target() == null ? current : evalNode(proj.target(), current);
            if (!(target instanceof Map<?, ?> map)) {
                return null;
            }
            return projectList(new ArrayList<>(map.values()), proj.right());
        }
        if (node instanceof FlattenProjectionNode proj) {
            Object target = proj.target() == null ? current : evalNode(proj.target(), current);
            if (!(target instanceof List<?> list)) {
                return null;
            }
            List<Object> flattened = new ArrayList<>();
            for (Object item : list) {
                if (item instanceof List<?> nested) {
                    flattened.addAll(nested);
                } else if (item != null) {
                    flattened.add(item);
                }
            }
            return projectList(flattened, proj.right());
        }
        if (node instanceof FilterProjectionNode proj) {
            Object target = proj.target() == null ? current : evalNode(proj.target(), current);
            if (!(target instanceof List<?> list)) {
                return null;
            }
            List<Object> matched = new ArrayList<>();
            for (Object item : list) {
                if (isTruthy(evalNode(proj.condition(), item))) {
                    matched.add(item);
                }
            }
            return projectList(matched, proj.right());
        }
        if (node instanceof MultiSelectHashNode hash) {
            if (current == null) {
                return null;
            }
            Map<String, Object> result = new LinkedHashMap<>();
            for (Map.Entry<String, Node> entry : hash.entries().entrySet()) {
                result.put(entry.getKey(), evalNode(entry.getValue(), current));
            }
            return Collections.unmodifiableMap(result);
        }
        if (node instanceof MultiSelectListNode listNode) {
            if (current == null) {
                return null;
            }
            List<Object> result = new ArrayList<>(listNode.elements().size());
            for (Node elem : listNode.elements()) {
                result.add(evalNode(elem, current));
            }
            return Collections.unmodifiableList(result);
        }
        if (node instanceof NotNode not) {
            return !isTruthy(evalNode(not.operand(), current));
        }
        if (node instanceof LogicalNode log) {
            Object left = evalNode(log.left(), current);
            if ("&&".equals(log.op())) {
                return isTruthy(left) ? evalNode(log.right(), current) : left;
            }
            if ("||".equals(log.op())) {
                return isTruthy(left) ? left : evalNode(log.right(), current);
            }
            throw new JmesPathException("Unknown logical operator: " + log.op());
        }
        if (node instanceof CompareNode cmp) {
            Object left = evalNode(cmp.left(), current);
            Object right = evalNode(cmp.right(), current);
            return evalCompare(cmp.op(), left, right);
        }
        if (node instanceof FunctionCallNode fn) {
            return evalFunction(fn.name(), fn.args(), current);
        }
        throw new JmesPathException("Unsupported AST node: " + node);
    }

    private static List<Object> projectList(List<?> source, Node right) {
        if (right == null) {
            return Collections.unmodifiableList(new ArrayList<>(source));
        }
        List<Object> projected = new ArrayList<>();
        for (Object item : source) {
            Object val = evalNode(right, item);
            if (val != null) {
                projected.add(val);
            }
        }
        return Collections.unmodifiableList(projected);
    }

    private static Object evalFunction(String name, List<Node> argNodes, Object current) {
        return switch (name) {
            case "length" -> {
                requireArgCount(name, argNodes, 1);
                Object v = evalNode(argNodes.get(0), current);
                if (v instanceof List<?> l) yield l.size();
                if (v instanceof Map<?, ?> m) yield m.size();
                if (v instanceof String s) yield s.length();
                throw new JmesPathException("length() expects list, map, or string");
            }
            case "sort_by" -> {
                requireArgCount(name, argNodes, 2);
                Object listObj = evalNode(argNodes.get(0), current);
                Object refObj = evalNode(argNodes.get(1), current);
                if (!(listObj instanceof List<?> list)) {
                    throw new JmesPathException("sort_by() first argument must be a list");
                }
                if (!(refObj instanceof ExprRefNode ref)) {
                    throw new JmesPathException("sort_by() second argument must be an expression reference (&expr)");
                }
                List<Object> copy = new ArrayList<>(list);
                copy.sort(Comparator.comparing(
                        item -> evalNode(ref.expr(), item),
                        JmesPathEngine::compareSortKeys
                ));
                yield Collections.unmodifiableList(copy);
            }
            case "keys" -> {
                requireArgCount(name, argNodes, 1);
                Object v = evalNode(argNodes.get(0), current);
                if (!(v instanceof Map<?, ?> m)) {
                    throw new JmesPathException("keys() expects a map/object");
                }
                yield Collections.unmodifiableList(new ArrayList<>(m.keySet()));
            }
            case "values" -> {
                requireArgCount(name, argNodes, 1);
                Object v = evalNode(argNodes.get(0), current);
                if (!(v instanceof Map<?, ?> m)) {
                    throw new JmesPathException("values() expects a map/object");
                }
                yield Collections.unmodifiableList(new ArrayList<>(m.values()));
            }
            case "reverse" -> {
                requireArgCount(name, argNodes, 1);
                Object v = evalNode(argNodes.get(0), current);
                if (v instanceof List<?> l) {
                    List<Object> copy = new ArrayList<>(l);
                    Collections.reverse(copy);
                    yield Collections.unmodifiableList(copy);
                }
                if (v instanceof String s) {
                    yield new StringBuilder(s).reverse().toString();
                }
                throw new JmesPathException("reverse() expects a list or string");
            }
            case "contains" -> {
                requireArgCount(name, argNodes, 2);
                Object subject = evalNode(argNodes.get(0), current);
                Object search = evalNode(argNodes.get(1), current);
                if (subject instanceof String s && search instanceof String sub) {
                    yield s.contains(sub);
                }
                if (subject instanceof Collection<?> col) {
                    yield col.stream().anyMatch(e -> areEqual(e, search));
                }
                yield false;
            }
            case "not_null" -> {
                if (argNodes.isEmpty()) {
                    throw new JmesPathException("not_null() requires at least 1 argument");
                }
                for (Node arg : argNodes) {
                    Object v = evalNode(arg, current);
                    if (v != null) {
                        yield v;
                    }
                }
                yield null;
            }
            default -> throw new JmesPathException("Unknown JMESPath function: " + name);
        };
    }

    private static void requireArgCount(String fn, List<Node> args, int expected) {
        if (args.size() != expected) {
            throw new JmesPathException(fn + "() expects " + expected + " argument(s), got " + args.size());
        }
    }

    private static int compareSortKeys(Object a, Object b) {
        if (a == b) return 0;
        if (a == null) return 1;
        if (b == null) return -1;
        if (a instanceof Number na && b instanceof Number nb) {
            return Double.compare(na.doubleValue(), nb.doubleValue());
        }
        if (a instanceof String sa && b instanceof String sb) {
            return sa.compareTo(sb);
        }
        throw new JmesPathException("sort_by() keys must be numbers or strings");
    }

    private static boolean evalCompare(String op, Object left, Object right) {
        if ("==".equals(op)) return areEqual(left, right);
        if ("!=".equals(op)) return !areEqual(left, right);
        if (left instanceof Number ln && right instanceof Number rn) {
            int cmp = Double.compare(ln.doubleValue(), rn.doubleValue());
            return switch (op) {
                case "<" -> cmp < 0;
                case "<=" -> cmp <= 0;
                case ">" -> cmp > 0;
                case ">=" -> cmp >= 0;
                default -> false;
            };
        }
        if (left instanceof String ls && right instanceof String rs) {
            int cmp = ls.compareTo(rs);
            return switch (op) {
                case "<" -> cmp < 0;
                case "<=" -> cmp <= 0;
                case ">" -> cmp > 0;
                case ">=" -> cmp >= 0;
                default -> false;
            };
        }
        return false;
    }

    private static boolean areEqual(Object a, Object b) {
        if (a == b) return true;
        if (a == null || b == null) return false;
        if (a instanceof Number na && b instanceof Number nb) {
            return Double.compare(na.doubleValue(), nb.doubleValue()) == 0;
        }
        return Objects.equals(a, b);
    }

    private static boolean isTruthy(Object val) {
        if (val == null) return false;
        if (val instanceof Boolean b) return b;
        if (val instanceof String s) return !s.isEmpty();
        if (val instanceof Collection<?> c) return !c.isEmpty();
        if (val instanceof Map<?, ?> m) return !m.isEmpty();
        return true;
    }

    private static int normalizeSliceBound(int bound, int size) {
        int resolved = bound < 0 ? size + bound : bound;
        return Math.max(0, Math.min(size, resolved));
    }

    // ==================== Lexer ====================

    enum TokenType {
        IDENT, NUMBER, STRING, BOOL, NULL,
        DOT, STAR, PIPE, AT, AMP, COLON, COMMA, QUESTION,
        LPAREN, RPAREN, LBRACKET, RBRACKET, LBRACE, RBRACE,
        EQ, NEQ, LT, LTE, GT, GTE, AND, OR, NOT,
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
            if (c == '`') {
                i++;
                int start = i;
                while (i < n && src.charAt(i) != '`') {
                    i++;
                }
                if (i >= n) {
                    throw new JmesPathException("Unterminated backtick literal");
                }
                String inner = src.substring(start, i).trim();
                i++; // consume closing `
                tokens.add(parseBacktickLiteral(inner));
                continue;
            }
            if (c == '\'' || c == '"') {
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
                    throw new JmesPathException("Unterminated string literal");
                }
                tokens.add(new Token(TokenType.STRING, sb.toString(), sb.toString()));
                continue;
            }
            if (Character.isDigit(c) || (c == '-' && i + 1 < n && Character.isDigit(src.charAt(i + 1)))) {
                int start = i;
                if (c == '-') i++;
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
                while (i < n && (Character.isLetterOrDigit(src.charAt(i)) || src.charAt(i) == '_')) {
                    i++;
                }
                String word = src.substring(start, i);
                switch (word) {
                    case "true" -> tokens.add(new Token(TokenType.BOOL, word, Boolean.TRUE));
                    case "false" -> tokens.add(new Token(TokenType.BOOL, word, Boolean.FALSE));
                    case "null" -> tokens.add(new Token(TokenType.NULL, word, null));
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
                    case "&&" -> TokenType.AND;
                    case "||" -> TokenType.OR;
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
                case '*' -> TokenType.STAR;
                case '|' -> TokenType.PIPE;
                case '@' -> TokenType.AT;
                case '&' -> TokenType.AMP;
                case ':' -> TokenType.COLON;
                case ',' -> TokenType.COMMA;
                case '?' -> TokenType.QUESTION;
                case '(' -> TokenType.LPAREN;
                case ')' -> TokenType.RPAREN;
                case '[' -> TokenType.LBRACKET;
                case ']' -> TokenType.RBRACKET;
                case '{' -> TokenType.LBRACE;
                case '}' -> TokenType.RBRACE;
                case '<' -> TokenType.LT;
                case '>' -> TokenType.GT;
                case '!' -> TokenType.NOT;
                default -> throw new JmesPathException("Unexpected character '" + c + "' at index " + i);
            };
            tokens.add(new Token(single, String.valueOf(c), null));
            i++;
        }
        tokens.add(new Token(TokenType.EOF, "", null));
        return tokens;
    }

    private static Token parseBacktickLiteral(String inner) {
        if ("true".equals(inner)) return new Token(TokenType.BOOL, inner, Boolean.TRUE);
        if ("false".equals(inner)) return new Token(TokenType.BOOL, inner, Boolean.FALSE);
        if ("null".equals(inner)) return new Token(TokenType.NULL, inner, null);
        if (inner.length() >= 2 && inner.startsWith("\"") && inner.endsWith("\"")) {
            String unquoted = inner.substring(1, inner.length() - 1);
            return new Token(TokenType.STRING, unquoted, unquoted);
        }
        try {
            if (inner.contains(".")) {
                return new Token(TokenType.NUMBER, inner, Double.parseDouble(inner));
            }
            return new Token(TokenType.NUMBER, inner, Long.parseLong(inner));
        } catch (NumberFormatException e) {
            return new Token(TokenType.STRING, inner, inner);
        }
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
                throw new JmesPathException("Unexpected trailing token: " + peek().text());
            }
            return expr;
        }

        private Node parsePipe() {
            Node left = parseOr();
            while (match(TokenType.PIPE)) {
                left = new PipeNode(left, parseOr());
            }
            return left;
        }

        private Node parseOr() {
            Node left = parseAnd();
            while (match(TokenType.OR)) {
                left = new LogicalNode("||", left, parseAnd());
            }
            return left;
        }

        private Node parseAnd() {
            Node left = parseComparison();
            while (match(TokenType.AND)) {
                left = new LogicalNode("&&", left, parseComparison());
            }
            return left;
        }

        private Node parseComparison() {
            Node left = parseUnary();
            TokenType t = peek().type();
            if (t == TokenType.EQ || t == TokenType.NEQ || t == TokenType.LT ||
                    t == TokenType.LTE || t == TokenType.GT || t == TokenType.GTE) {
                String op = advance().text();
                return new CompareNode(op, left, parseUnary());
            }
            return left;
        }

        private Node parseUnary() {
            if (match(TokenType.NOT)) {
                return new NotNode(parseUnary());
            }
            if (match(TokenType.AMP)) {
                return new ExprRefNode(parseChain());
            }
            return parseChain();
        }

        private Node parseChain() {
            Node expr = parsePrimary();
            return parseSuffix(expr);
        }

        private Node parseSuffix(Node base) {
            Node current = base;
            while (true) {
                if (match(TokenType.DOT)) {
                    if (match(TokenType.STAR)) {
                        Node projectedRhs = parseProjectionRhs();
                        return new ObjectProjectionNode(current, projectedRhs);
                    }
                    Node rhs = parseDotRhs();
                    current = new SubExprNode(current, rhs);
                } else if (peek().type() == TokenType.LBRACKET) {
                    Node bracketNode = parseBracketSuffix(current);
                    if (bracketNode instanceof ListProjectionNode
                            || bracketNode instanceof FlattenProjectionNode
                            || bracketNode instanceof FilterProjectionNode) {
                        return bracketNode;
                    }
                    current = bracketNode;
                } else {
                    break;
                }
            }
            return current;
        }

        private Node parseProjectionRhs() {
            if (peek().type() == TokenType.DOT) {
                advance();
                if (match(TokenType.STAR)) {
                    return new ObjectProjectionNode(null, parseProjectionRhs());
                }
                Node first = parseDotRhs();
                return parseSuffix(first);
            }
            if (peek().type() == TokenType.LBRACKET) {
                return parseBracketSuffix(null);
            }
            return null;
        }

        private Node parseDotRhs() {
            Token t = peek();
            if (t.type() == TokenType.IDENT) {
                advance();
                return new FieldNode(t.text());
            }
            if (t.type() == TokenType.STRING) {
                advance();
                return new FieldNode(t.text());
            }
            if (t.type() == TokenType.LBRACE) {
                return parseMultiSelectHash();
            }
            if (t.type() == TokenType.LBRACKET) {
                return parseMultiSelectList();
            }
            throw new JmesPathException("Expected identifier, '{', or '[' after '.', found: " + t.text());
        }

        private Node parseBracketSuffix(Node target) {
            expect(TokenType.LBRACKET, "Expected '['");
            if (match(TokenType.RBRACKET)) {
                return new FlattenProjectionNode(target, parseProjectionRhs());
            }
            if (match(TokenType.STAR)) {
                expect(TokenType.RBRACKET, "Expected ']' after '*'");
                return new ListProjectionNode(target, parseProjectionRhs());
            }
            if (match(TokenType.QUESTION)) {
                Node cond = parseOr();
                expect(TokenType.RBRACKET, "Expected ']' after filter condition");
                return new FilterProjectionNode(target, cond, parseProjectionRhs());
            }
            // Index or slice: [n], [start:end], [:end], [start:]
            Integer start = null;
            if (peek().type() == TokenType.NUMBER) {
                start = Math.toIntExact(((Number) advance().value()).longValue());
            }
            if (match(TokenType.COLON)) {
                Integer end = null;
                if (peek().type() == TokenType.NUMBER) {
                    end = Math.toIntExact(((Number) advance().value()).longValue());
                }
                expect(TokenType.RBRACKET, "Expected ']' after slice");
                return new SliceNode(target, start, end);
            }
            if (start == null) {
                throw new JmesPathException("Expected index, '*', '?', or ':' inside '['");
            }
            expect(TokenType.RBRACKET, "Expected ']' after index");
            return new IndexNode(target, start);
        }

        private Node parsePrimary() {
            Token t = peek();
            return switch (t.type()) {
                case AT -> {
                    advance();
                    yield new CurrentNode();
                }
                case NUMBER, STRING, BOOL, NULL -> {
                    advance();
                    yield new LiteralNode(t.value());
                }
                case STAR -> {
                    advance();
                    yield new ObjectProjectionNode(null, parseProjectionRhs());
                }
                case IDENT -> {
                    advance();
                    if (match(TokenType.LPAREN)) {
                        List<Node> args = new ArrayList<>();
                        if (peek().type() != TokenType.RPAREN) {
                            do {
                                args.add(parsePipe());
                            } while (match(TokenType.COMMA));
                        }
                        expect(TokenType.RPAREN, "Expected ')' after function arguments");
                        yield new FunctionCallNode(t.text(), args);
                    }
                    yield new FieldNode(t.text());
                }
                case LPAREN -> {
                    advance();
                    Node inner = parsePipe();
                    expect(TokenType.RPAREN, "Expected ')'");
                    yield inner;
                }
                case LBRACE -> parseMultiSelectHash();
                case LBRACKET -> {
                    // Disambiguate bracket prefix ([0], [*], [?cond], []) vs multi-select list ([a, b])
                    Token next = tokens.get(pos + 1);
                    if (next.type() == TokenType.RBRACKET
                            || next.type() == TokenType.STAR
                            || next.type() == TokenType.QUESTION
                            || next.type() == TokenType.COLON
                            || (next.type() == TokenType.NUMBER && (tokens.get(pos + 2).type() == TokenType.RBRACKET || tokens.get(pos + 2).type() == TokenType.COLON))) {
                        yield parseBracketSuffix(null);
                    }
                    yield parseMultiSelectList();
                }
                default -> throw new JmesPathException("Unexpected token: " + t.text());
            };
        }

        private Node parseMultiSelectHash() {
            expect(TokenType.LBRACE, "Expected '{'");
            Map<String, Node> entries = new LinkedHashMap<>();
            if (peek().type() == TokenType.RBRACE) {
                throw new JmesPathException("Multi-select hash must not be empty");
            }
            do {
                Token key = peek();
                if (key.type() != TokenType.IDENT && key.type() != TokenType.STRING) {
                    throw new JmesPathException("Expected key identifier in multi-select hash, found: " + key.text());
                }
                advance();
                expect(TokenType.COLON, "Expected ':' in multi-select hash");
                Node val = parsePipe();
                entries.put(key.text(), val);
            } while (match(TokenType.COMMA));
            expect(TokenType.RBRACE, "Expected '}'");
            return new MultiSelectHashNode(entries);
        }

        private Node parseMultiSelectList() {
            expect(TokenType.LBRACKET, "Expected '['");
            List<Node> elems = new ArrayList<>();
            if (peek().type() == TokenType.RBRACKET) {
                throw new JmesPathException("Multi-select list must not be empty");
            }
            do {
                elems.add(parsePipe());
            } while (match(TokenType.COMMA));
            expect(TokenType.RBRACKET, "Expected ']'");
            return new MultiSelectListNode(elems);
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
                throw new JmesPathException(msg + " (found '" + peek().text() + "')");
            }
            return advance();
        }
    }
}
