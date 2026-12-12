package com.msp.dsl.cel;

import java.lang.reflect.Method;
import java.lang.reflect.RecordComponent;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * Google CEL-lite safe policy expression compiler and evaluator in pure Java 21.
 *
 * <p>Supports dot property access ({@code request.user.role == "admin"}), {@code in} list/map
 * membership, {@code size()}, {@code startsWith()}, {@code endsWith()}, {@code contains()},
 * ternary {@code ?:}, short-circuiting boolean logic ({@code &&}, {@code ||}, {@code !}),
 * comparisons, arithmetic, list/map literals, and indexing.</p>
 */
public final class CelEvaluator {

    private CelEvaluator() {
    }

    public static CelExpression compile(String expression) {
        if (expression == null || expression.isBlank()) {
            throw new CelException("CEL expression must not be null or blank");
        }
        List<Token> tokens = tokenize(expression);
        Parser parser = new Parser(tokens);
        Node root = parser.parse();
        return new CelExpression(expression, root);
    }

    public static Object eval(String expression, Map<String, ?> context) {
        return compile(expression).evaluate(context);
    }

    public static boolean evalBoolean(String expression, Map<String, ?> context) {
        return compile(expression).evaluateAsBoolean(context);
    }

    // ==================== AST ====================

    sealed interface Node permits
            LiteralNode, IdentNode, ListNode, MapNode,
            UnaryNode, BinaryNode, TernaryNode,
            SelectNode, IndexNode, CallNode, MethodCallNode {
    }

    record LiteralNode(Object value) implements Node {}
    record IdentNode(String name) implements Node {}
    record ListNode(List<Node> elements) implements Node {}
    record MapNode(List<Map.Entry<Node, Node>> entries) implements Node {}
    record UnaryNode(String op, Node operand) implements Node {}
    record BinaryNode(String op, Node left, Node right) implements Node {}
    record TernaryNode(Node condition, Node thenBranch, Node elseBranch) implements Node {}
    record SelectNode(Node target, String field) implements Node {}
    record IndexNode(Node target, Node index) implements Node {}
    record CallNode(String function, List<Node> args) implements Node {}
    record MethodCallNode(Node target, String method, List<Node> args) implements Node {}

    // ==================== Evaluator ====================

    static Object evalNode(Node node, Map<String, ?> ctx) {
        if (node instanceof LiteralNode lit) {
            return lit.value();
        }
        if (node instanceof IdentNode id) {
            if (!ctx.containsKey(id.name())) {
                throw new CelException("Undeclared identifier: " + id.name());
            }
            return ctx.get(id.name());
        }
        if (node instanceof ListNode listNode) {
            List<Object> out = new ArrayList<>(listNode.elements().size());
            for (Node elem : listNode.elements()) {
                out.add(evalNode(elem, ctx));
            }
            return Collections.unmodifiableList(out);
        }
        if (node instanceof MapNode mapNode) {
            Map<Object, Object> out = new LinkedHashMap<>();
            for (Map.Entry<Node, Node> entry : mapNode.entries()) {
                out.put(evalNode(entry.getKey(), ctx), evalNode(entry.getValue(), ctx));
            }
            return Collections.unmodifiableMap(out);
        }
        if (node instanceof UnaryNode unary) {
            Object val = evalNode(unary.operand(), ctx);
            return switch (unary.op()) {
                case "!" -> !requireBoolean(val, "!");
                case "-" -> negate(val);
                default -> throw new CelException("Unsupported unary operator: " + unary.op());
            };
        }
        if (node instanceof TernaryNode ternary) {
            boolean cond = requireBoolean(evalNode(ternary.condition(), ctx), "?:");
            return cond ? evalNode(ternary.thenBranch(), ctx) : evalNode(ternary.elseBranch(), ctx);
        }
        if (node instanceof BinaryNode bin) {
            if ("&&".equals(bin.op())) {
                boolean left = requireBoolean(evalNode(bin.left(), ctx), "&&");
                return left && requireBoolean(evalNode(bin.right(), ctx), "&&");
            }
            if ("||".equals(bin.op())) {
                boolean left = requireBoolean(evalNode(bin.left(), ctx), "||");
                return left || requireBoolean(evalNode(bin.right(), ctx), "||");
            }
            Object left = evalNode(bin.left(), ctx);
            Object right = evalNode(bin.right(), ctx);
            return switch (bin.op()) {
                case "==" -> areEqual(left, right);
                case "!=" -> !areEqual(left, right);
                case "<" -> compareValues(left, right) < 0;
                case "<=" -> compareValues(left, right) <= 0;
                case ">" -> compareValues(left, right) > 0;
                case ">=" -> compareValues(left, right) >= 0;
                case "in" -> evalIn(left, right);
                case "+" -> evalAdd(left, right);
                case "-" -> evalNumeric(left, right, "-");
                case "*" -> evalNumeric(left, right, "*");
                case "/" -> evalNumeric(left, right, "/");
                case "%" -> evalNumeric(left, right, "%");
                default -> throw new CelException("Unsupported binary operator: " + bin.op());
            };
        }
        if (node instanceof SelectNode sel) {
            Object target = evalNode(sel.target(), ctx);
            return readProperty(target, sel.field());
        }
        if (node instanceof IndexNode idx) {
            Object target = evalNode(idx.target(), ctx);
            Object index = evalNode(idx.index(), ctx);
            return readIndex(target, index);
        }
        if (node instanceof CallNode call) {
            List<Object> args = new ArrayList<>(call.args().size());
            for (Node arg : call.args()) {
                args.add(evalNode(arg, ctx));
            }
            return evalGlobalFunction(call.function(), args);
        }
        if (node instanceof MethodCallNode mc) {
            Object target = evalNode(mc.target(), ctx);
            List<Object> args = new ArrayList<>(mc.args().size());
            for (Node arg : mc.args()) {
                args.add(evalNode(arg, ctx));
            }
            return evalMethod(target, mc.method(), args);
        }
        throw new CelException("Unsupported AST node: " + node);
    }

    private static Object evalGlobalFunction(String fn, List<Object> args) {
        if ("size".equals(fn)) {
            if (args.size() != 1) {
                throw new CelException("size() expects exactly 1 argument, got " + args.size());
            }
            return computeSize(args.get(0));
        }
        throw new CelException("Unsupported global function: " + fn);
    }

    private static Object evalMethod(Object target, String method, List<Object> args) {
        return switch (method) {
            case "size" -> {
                if (!args.isEmpty()) {
                    throw new CelException("size() method expects 0 arguments");
                }
                yield computeSize(target);
            }
            case "startsWith" -> {
                if (args.size() != 1 || !(target instanceof String s) || !(args.get(0) instanceof String prefix)) {
                    throw new CelException("startsWith(prefix) requires String target and String argument");
                }
                yield s.startsWith(prefix);
            }
            case "endsWith" -> {
                if (args.size() != 1 || !(target instanceof String s) || !(args.get(0) instanceof String suffix)) {
                    throw new CelException("endsWith(suffix) requires String target and String argument");
                }
                yield s.endsWith(suffix);
            }
            case "contains" -> {
                if (args.size() != 1) {
                    throw new CelException("contains() expects exactly 1 argument");
                }
                if (target instanceof String s && args.get(0) instanceof String sub) {
                    yield s.contains(sub);
                }
                if (target instanceof Collection<?> col) {
                    yield col.stream().anyMatch(e -> areEqual(e, args.get(0)));
                }
                throw new CelException("contains() requires String or Collection target");
            }
            default -> throw new CelException("Unsupported method: " + method);
        };
    }

    private static long computeSize(Object target) {
        if (target instanceof String s) {
            return s.length();
        }
        if (target instanceof Collection<?> col) {
            return col.size();
        }
        if (target instanceof Map<?, ?> map) {
            return map.size();
        }
        throw new CelException("size() unsupported for type: " + (target == null ? "null" : target.getClass().getSimpleName()));
    }

    private static boolean evalIn(Object elem, Object container) {
        if (container instanceof Collection<?> col) {
            for (Object item : col) {
                if (areEqual(elem, item)) {
                    return true;
                }
            }
            return false;
        }
        if (container instanceof Map<?, ?> map) {
            for (Object key : map.keySet()) {
                if (areEqual(elem, key)) {
                    return true;
                }
            }
            return false;
        }
        throw new CelException("'in' operator requires a List or Map on the right-hand side");
    }

    private static Object evalAdd(Object left, Object right) {
        if (left instanceof String ls && right instanceof String rs) {
            return ls + rs;
        }
        if (left instanceof List<?> ll && right instanceof List<?> rl) {
            List<Object> combined = new ArrayList<>(ll.size() + rl.size());
            combined.addAll(ll);
            combined.addAll(rl);
            return Collections.unmodifiableList(combined);
        }
        return evalNumeric(left, right, "+");
    }

    private static Object evalNumeric(Object left, Object right, String op) {
        if (!(left instanceof Number ln) || !(right instanceof Number rn)) {
            throw new CelException("Operator '" + op + "' requires numeric operands");
        }
        boolean bothIntegral = isIntegral(ln) && isIntegral(rn);
        if (bothIntegral) {
            long a = ln.longValue();
            long b = rn.longValue();
            return switch (op) {
                case "+" -> a + b;
                case "-" -> a - b;
                case "*" -> a * b;
                case "/" -> {
                    if (b == 0) throw new CelException("Division by zero");
                    yield a / b;
                }
                case "%" -> {
                    if (b == 0) throw new CelException("Modulo by zero");
                    yield a % b;
                }
                default -> throw new CelException("Unknown numeric op: " + op);
            };
        }
        double a = ln.doubleValue();
        double b = rn.doubleValue();
        return switch (op) {
            case "+" -> a + b;
            case "-" -> a - b;
            case "*" -> a * b;
            case "/" -> {
                if (b == 0.0) throw new CelException("Division by zero");
                yield a / b;
            }
            case "%" -> {
                if (b == 0.0) throw new CelException("Modulo by zero");
                yield a % b;
            }
            default -> throw new CelException("Unknown numeric op: " + op);
        };
    }

    private static Object negate(Object val) {
        if (val instanceof Number n) {
            if (isIntegral(n)) {
                return -n.longValue();
            }
            return -n.doubleValue();
        }
        throw new CelException("Unary '-' requires a numeric operand");
    }

    private static boolean requireBoolean(Object val, String op) {
        if (val instanceof Boolean b) {
            return b;
        }
        throw new CelException("Operator '" + op + "' requires boolean operand, got: " +
                (val == null ? "null" : val.getClass().getSimpleName()));
    }

    private static boolean areEqual(Object a, Object b) {
        if (a == b) return true;
        if (a == null || b == null) return false;
        if (a instanceof Number na && b instanceof Number nb) {
            if (isIntegral(na) && isIntegral(nb)) {
                return na.longValue() == nb.longValue();
            }
            return Double.compare(na.doubleValue(), nb.doubleValue()) == 0;
        }
        return Objects.equals(a, b);
    }

    @SuppressWarnings("unchecked")
    private static int compareValues(Object a, Object b) {
        if (a instanceof Number na && b instanceof Number nb) {
            if (isIntegral(na) && isIntegral(nb)) {
                return Long.compare(na.longValue(), nb.longValue());
            }
            return Double.compare(na.doubleValue(), nb.doubleValue());
        }
        if (a instanceof String sa && b instanceof String sb) {
            return sa.compareTo(sb);
        }
        if (a instanceof Comparable<?> ca && b != null && a.getClass().isInstance(b)) {
            return ((Comparable<Object>) ca).compareTo(b);
        }
        throw new CelException("Cannot compare incompatible types: " +
                (a == null ? "null" : a.getClass().getSimpleName()) + " and " +
                (b == null ? "null" : b.getClass().getSimpleName()));
    }

    private static boolean isIntegral(Number n) {
        return n instanceof Byte || n instanceof Short || n instanceof Integer || n instanceof Long;
    }

    private static Object readProperty(Object target, String field) {
        if (target == null) {
            throw new CelException("Cannot access property '" + field + "' on null");
        }
        if (target instanceof Map<?, ?> map) {
            if (!map.containsKey(field)) {
                throw new CelException("No such key '" + field + "' in map");
            }
            return map.get(field);
        }
        Class<?> cls = target.getClass();
        if (cls.isRecord()) {
            for (RecordComponent rc : cls.getRecordComponents()) {
                if (rc.getName().equals(field)) {
                    try {
                        Method accessor = rc.getAccessor();
                        accessor.trySetAccessible();
                        return accessor.invoke(target);
                    } catch (ReflectiveOperationException e) {
                        throw new CelException("Failed to read record component '" + field + "'", e);
                    }
                }
            }
        }
        String cap = Character.toUpperCase(field.charAt(0)) + field.substring(1);
        for (String getterName : new String[]{"get" + cap, "is" + cap}) {
            if ("getClass".equals(getterName)) {
                continue;
            }
            try {
                Method m = cls.getMethod(getterName);
                if (m.getDeclaringClass() != Object.class && m.getParameterCount() == 0) {
                    return m.invoke(target);
                }
            } catch (NoSuchMethodException ignored) {
                // try next candidate
            } catch (ReflectiveOperationException e) {
                throw new CelException("Failed to invoke getter '" + getterName + "'", e);
            }
        }
        throw new CelException("No such property '" + field + "' on type " + cls.getSimpleName());
    }

    private static Object readIndex(Object target, Object index) {
        if (target == null) {
            throw new CelException("Cannot index into null");
        }
        if (target instanceof List<?> list) {
            if (!(index instanceof Number n) || !isIntegral(n)) {
                throw new CelException("List index must be an integer");
            }
            int i = Math.toIntExact(n.longValue());
            if (i < 0 || i >= list.size()) {
                throw new CelException("List index out of bounds: " + i);
            }
            return list.get(i);
        }
        if (target instanceof Map<?, ?> map) {
            if (!map.containsKey(index)) {
                throw new CelException("Map key not found: " + index);
            }
            return map.get(index);
        }
        throw new CelException("Indexing unsupported on type: " + target.getClass().getSimpleName());
    }

    // ==================== Lexer ====================

    enum TokenType {
        IDENT, NUMBER, STRING, BOOL, NULL,
        DOT, COMMA, COLON, QUESTION,
        LPAREN, RPAREN, LBRACKET, RBRACKET, LBRACE, RBRACE,
        EQ, NEQ, LT, LTE, GT, GTE,
        AND, OR, NOT, IN,
        PLUS, MINUS, STAR, SLASH, PERCENT,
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
                        char esc = src.charAt(i++);
                        switch (esc) {
                            case 'n' -> sb.append('\n');
                            case 'r' -> sb.append('\r');
                            case 't' -> sb.append('\t');
                            case '\\' -> sb.append('\\');
                            case '"' -> sb.append('"');
                            case '\'' -> sb.append('\'');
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
                    throw new CelException("Unterminated string literal");
                }
                tokens.add(new Token(TokenType.STRING, sb.toString(), sb.toString()));
                continue;
            }
            if (Character.isDigit(c)) {
                int start = i;
                boolean isFloat = false;
                while (i < n && Character.isDigit(src.charAt(i))) {
                    i++;
                }
                if (i < n && src.charAt(i) == '.' && i + 1 < n && Character.isDigit(src.charAt(i + 1))) {
                    isFloat = true;
                    i++;
                    while (i < n && Character.isDigit(src.charAt(i))) {
                        i++;
                    }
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
                    case "in" -> tokens.add(new Token(TokenType.IN, word, null));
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
                case '!' -> TokenType.NOT;
                case '+' -> TokenType.PLUS;
                case '-' -> TokenType.MINUS;
                case '*' -> TokenType.STAR;
                case '/' -> TokenType.SLASH;
                case '%' -> TokenType.PERCENT;
                default -> throw new CelException("Unexpected character '" + c + "' at index " + i);
            };
            tokens.add(new Token(single, String.valueOf(c), null));
            i++;
        }
        tokens.add(new Token(TokenType.EOF, "", null));
        return tokens;
    }

    // ==================== Recursive Descent Parser ====================

    private static final class Parser {
        private final List<Token> tokens;
        private int pos = 0;

        Parser(List<Token> tokens) {
            this.tokens = tokens;
        }

        Node parse() {
            Node expr = parseTernary();
            if (peek().type() != TokenType.EOF) {
                throw new CelException("Unexpected trailing token: " + peek().text());
            }
            return expr;
        }

        private Node parseTernary() {
            Node cond = parseOr();
            if (match(TokenType.QUESTION)) {
                Node thenExpr = parseTernary();
                expect(TokenType.COLON, "Expected ':' in ternary expression");
                Node elseExpr = parseTernary();
                return new TernaryNode(cond, thenExpr, elseExpr);
            }
            return cond;
        }

        private Node parseOr() {
            Node left = parseAnd();
            while (match(TokenType.OR)) {
                left = new BinaryNode("||", left, parseAnd());
            }
            return left;
        }

        private Node parseAnd() {
            Node left = parseComparison();
            while (match(TokenType.AND)) {
                left = new BinaryNode("&&", left, parseComparison());
            }
            return left;
        }

        private Node parseComparison() {
            Node left = parseAdditive();
            while (true) {
                TokenType t = peek().type();
                if (t == TokenType.EQ || t == TokenType.NEQ || t == TokenType.LT ||
                        t == TokenType.LTE || t == TokenType.GT || t == TokenType.GTE || t == TokenType.IN) {
                    String op = advance().text();
                    left = new BinaryNode(op, left, parseAdditive());
                } else {
                    break;
                }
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
            Node left = parseUnary();
            while (peek().type() == TokenType.STAR || peek().type() == TokenType.SLASH || peek().type() == TokenType.PERCENT) {
                String op = advance().text();
                left = new BinaryNode(op, left, parseUnary());
            }
            return left;
        }

        private Node parseUnary() {
            if (match(TokenType.NOT)) {
                return new UnaryNode("!", parseUnary());
            }
            if (match(TokenType.MINUS)) {
                return new UnaryNode("-", parseUnary());
            }
            return parsePostfix();
        }

        private Node parsePostfix() {
            Node expr = parsePrimary();
            while (true) {
                if (match(TokenType.DOT)) {
                    Token name = expect(TokenType.IDENT, "Expected property or method name after '.'");
                    if (match(TokenType.LPAREN)) {
                        List<Node> args = parseArgList();
                        expr = new MethodCallNode(expr, name.text(), args);
                    } else {
                        expr = new SelectNode(expr, name.text());
                    }
                } else if (match(TokenType.LBRACKET)) {
                    Node index = parseTernary();
                    expect(TokenType.RBRACKET, "Expected ']' after index expression");
                    expr = new IndexNode(expr, index);
                } else {
                    break;
                }
            }
            return expr;
        }

        private Node parsePrimary() {
            Token t = peek();
            return switch (t.type()) {
                case NUMBER, STRING, BOOL, NULL -> {
                    advance();
                    yield new LiteralNode(t.value());
                }
                case IDENT -> {
                    advance();
                    if (match(TokenType.LPAREN)) {
                        yield new CallNode(t.text(), parseArgList());
                    }
                    yield new IdentNode(t.text());
                }
                case LPAREN -> {
                    advance();
                    Node inner = parseTernary();
                    expect(TokenType.RPAREN, "Expected ')'");
                    yield inner;
                }
                case LBRACKET -> {
                    advance();
                    List<Node> elems = new ArrayList<>();
                    if (peek().type() != TokenType.RBRACKET) {
                        do {
                            elems.add(parseTernary());
                        } while (match(TokenType.COMMA));
                    }
                    expect(TokenType.RBRACKET, "Expected ']'");
                    yield new ListNode(elems);
                }
                case LBRACE -> {
                    advance();
                    List<Map.Entry<Node, Node>> entries = new ArrayList<>();
                    if (peek().type() != TokenType.RBRACE) {
                        do {
                            Node k = parseTernary();
                            expect(TokenType.COLON, "Expected ':' in map literal");
                            Node v = parseTernary();
                            entries.add(Map.entry(k, v));
                        } while (match(TokenType.COMMA));
                    }
                    expect(TokenType.RBRACE, "Expected '}'");
                    yield new MapNode(entries);
                }
                default -> throw new CelException("Unexpected token: " + t.text());
            };
        }

        private List<Node> parseArgList() {
            List<Node> args = new ArrayList<>();
            if (peek().type() != TokenType.RPAREN) {
                do {
                    args.add(parseTernary());
                } while (match(TokenType.COMMA));
            }
            expect(TokenType.RPAREN, "Expected ')' after arguments");
            return args;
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
                throw new CelException(msg + " (found '" + peek().text() + "')");
            }
            return advance();
        }
    }
}
