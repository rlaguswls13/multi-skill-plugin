package com.msp.fmt.hocon;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

/**
 * Zero-dependency Lightbend HOCON-lite configuration parser in pure Java 21.
 *
 * <p>Supports:
 * <ul>
 *   <li>Optional root braces {@code { ... }}</li>
 *   <li>Dotted path keys ({@code db.host = "localhost"}) and quoted path segments ({@code "a.b".c = 1})</li>
 *   <li>Optional {@code =} / {@code :} before object blocks ({@code server { port = 8080 }})</li>
 *   <li>{@code #} and {@code //} line comments</li>
 *   <li>Deep object merging across repeated keys and dotted paths</li>
 *   <li>Required {@code ${path}} and optional {@code ${?path}} substitutions, including string concatenation and cycle detection</li>
 *   <li>Quoted, triple-quoted ({@code """..."""}), and unquoted string values, numbers, booleans, {@code null}, and arrays</li>
 * </ul>
 */
public final class HoconParser {

    private static final Object OMIT = new Object();

    private final String input;
    private final int length;
    private int pos;
    private int line = 1;
    private int col = 1;

    private HoconParser(String input) {
        this.input = Objects.requireNonNull(input, "input must not be null");
        this.length = input.length();
    }

    /**
     * Parses a HOCON-lite configuration string into a nested {@link Map}.
     */
    public static Map<String, Object> parse(String hocon) {
        return parse(hocon, Collections.emptyMap());
    }

    /**
     * Parses a HOCON-lite configuration string with an external variable fallback map
     * (e.g., environment variables or system properties) for {@code ${var}} / {@code ${?var}} resolution.
     */
    @SuppressWarnings("unchecked")
    public static Map<String, Object> parse(String hocon, Map<String, ?> externalVars) {
        Objects.requireNonNull(externalVars, "externalVars must not be null");
        HoconParser parser = new HoconParser(hocon);
        ObjNode root = parser.parseRoot();
        Resolver resolver = new Resolver(root, externalVars);
        Object resolved = resolver.resolve(root, new HashSet<>());
        return (Map<String, Object>) resolved;
    }

    // --- AST Nodes ---

    private sealed interface Node permits ObjNode, ArrNode, LiteralNode, SubNode, ConcatNode, FallbackNode {}

    private static final class ObjNode implements Node {
        final Map<String, Node> entries = new LinkedHashMap<>();

        void putPath(List<String> path, Node value) {
            ObjNode current = this;
            for (int i = 0; i < path.size() - 1; i++) {
                String seg = path.get(i);
                Node existing = current.entries.get(seg);
                if (existing instanceof ObjNode obj) {
                    current = obj;
                } else {
                    ObjNode child = new ObjNode();
                    current.entries.put(seg, child);
                    current = child;
                }
            }
            String leaf = path.get(path.size() - 1);
            Node existing = current.entries.get(leaf);
            if (existing instanceof ObjNode existingObj && value instanceof ObjNode newObj) {
                mergeInto(existingObj, newObj);
            } else if (existing != null && containsOptionalSub(value)) {
                current.entries.put(leaf, new FallbackNode(existing, value));
            } else {
                current.entries.put(leaf, value);
            }
        }

        private static void mergeInto(ObjNode target, ObjNode source) {
            for (Map.Entry<String, Node> entry : source.entries.entrySet()) {
                String k = entry.getKey();
                Node v = entry.getValue();
                Node prev = target.entries.get(k);
                if (prev instanceof ObjNode prevObj && v instanceof ObjNode vObj) {
                    mergeInto(prevObj, vObj);
                } else if (prev != null && containsOptionalSub(v)) {
                    target.entries.put(k, new FallbackNode(prev, v));
                } else {
                    target.entries.put(k, v);
                }
            }
        }

        private static boolean containsOptionalSub(Node node) {
            return node instanceof SubNode sub && sub.optional;
        }
    }

    private record ArrNode(List<Node> elements) implements Node {}

    private record LiteralNode(Object value) implements Node {}

    private record SubNode(List<String> path, boolean optional, int line, int col) implements Node {}

    private record ConcatNode(List<Node> parts) implements Node {}

    private record FallbackNode(Node previous, Node override) implements Node {}

    // --- Parsing ---

    private ObjNode parseRoot() {
        skipWhitespaceAndComments(true);
        if (isEof()) {
            return new ObjNode();
        }
        if (peek() == '{') {
            ObjNode obj = parseObject();
            skipWhitespaceAndComments(true);
            if (!isEof()) {
                throw error("Unexpected trailing character '" + peek() + "'");
            }
            return obj;
        }
        ObjNode root = new ObjNode();
        parseObjectBody(root, false);
        return root;
    }

    private ObjNode parseObject() {
        consume('{');
        ObjNode obj = new ObjNode();
        parseObjectBody(obj, true);
        return obj;
    }

    private void parseObjectBody(ObjNode obj, boolean expectClosingBrace) {
        while (true) {
            skipWhitespaceAndComments(true);
            if (isEof()) {
                if (expectClosingBrace) {
                    throw error("Unterminated object, expected '}'");
                }
                return;
            }
            if (peek() == '}') {
                if (expectClosingBrace) {
                    advance();
                    return;
                }
                throw error("Unexpected '}' at root level");
            }
            List<String> path = parsePath();
            skipHorizontalWhitespaceAndComments();

            Node value;
            if (!isEof() && (peek() == '=' || peek() == ':')) {
                advance();
                skipWhitespaceAndComments(true);
                value = parseValue();
            } else if (!isEof() && peek() == '{') {
                // Optional '=' / ':' before object block
                value = parseObject();
            } else {
                throw error("Expected '=', ':', or '{' after key '" + String.join(".", path) + "'");
            }

            obj.putPath(path, value);

            // Entry separator: comma, newline, closing brace, or EOF
            skipHorizontalWhitespaceAndComments();
            if (!isEof()) {
                char c = peek();
                if (c == ',' || c == '\n' || c == '\r') {
                    advance();
                } else if (c == '}') {
                    // loop will consume '}'
                } else {
                    throw error("Expected newline, ',', or '}' after value, found '" + c + "'");
                }
            }
        }
    }

    private List<String> parsePath() {
        List<String> segments = new ArrayList<>();
        while (true) {
            if (isEof()) {
                throw error("Unexpected end of input while parsing key path");
            }
            char ch = peek();
            if (ch == '"') {
                segments.add(parseQuotedString());
            } else {
                String seg = parseUnquotedPathSegment();
                if (seg.isEmpty()) {
                    throw error("Expected key segment");
                }
                segments.add(seg);
            }
            if (!isEof() && peek() == '.') {
                advance();
                continue;
            }
            break;
        }
        return segments;
    }

    private String parseUnquotedPathSegment() {
        StringBuilder sb = new StringBuilder();
        while (!isEof()) {
            char ch = peek();
            if (ch == '.' || ch == '=' || ch == ':' || ch == '{' || ch == '}'
                    || ch == '[' || ch == ']' || ch == ',' || ch == '#'
                    || ch == '\n' || ch == '\r' || ch == ' ' || ch == '\t') {
                break;
            }
            if (ch == '/' && pos + 1 < length && input.charAt(pos + 1) == '/') {
                break;
            }
            sb.append(advance());
        }
        return sb.toString();
    }

    private Node parseValue() {
        skipHorizontalWhitespaceAndComments();
        if (isEof()) {
            throw error("Unexpected end of input while expecting a value");
        }
        char ch = peek();
        if (ch == '{') {
            return parseObject();
        }
        if (ch == '[') {
            return parseArray();
        }
        // Potentially a single value or value concatenation (e.g. "http://" ${host} ":" ${port})
        List<Node> parts = new ArrayList<>();
        while (!isEof()) {
            char c = peek();
            if (c == '\n' || c == '\r' || c == ',' || c == '}' || c == ']' || c == '#') {
                break;
            }
            if (c == '/' && pos + 1 < length && input.charAt(pos + 1) == '/') {
                break;
            }
            if (c == '$' && pos + 1 < length && input.charAt(pos + 1) == '{') {
                parts.add(parseSubstitution());
            } else if (c == '"') {
                if (pos + 2 < length && input.charAt(pos + 1) == '"' && input.charAt(pos + 2) == '"') {
                    parts.add(new LiteralNode(parseTripleQuotedString()));
                } else {
                    parts.add(new LiteralNode(parseQuotedString()));
                }
            } else if (c == ' ' || c == '\t') {
                // Consume horizontal whitespace; only keep if concatenating unquoted text
                StringBuilder ws = new StringBuilder();
                while (!isEof() && (peek() == ' ' || peek() == '\t')) {
                    ws.append(advance());
                }
                if (isEof() || peek() == '\n' || peek() == '\r' || peek() == ',' || peek() == '}'
                        || peek() == ']' || peek() == '#'
                        || (peek() == '/' && pos + 1 < length && input.charAt(pos + 1) == '/')) {
                    break;
                }
                // Whitespace between tokens in concatenation (e.g., "a" ${b} -> no extra space if quoted/sub,
                // keep space only for unquoted string continuation)
                if (!parts.isEmpty() && isUnquotedBoundary(parts.get(parts.size() - 1))) {
                    parts.add(new LiteralNode(ws.toString()));
                }
            } else {
                parts.add(parseUnquotedAtom(parts.isEmpty()));
            }
        }
        if (parts.isEmpty()) {
            throw error("Expected value");
        }
        if (parts.size() == 1) {
            return parts.get(0);
        }
        return new ConcatNode(parts);
    }

    private boolean isUnquotedBoundary(Node node) {
        return node instanceof LiteralNode lit && lit.value() instanceof String && !wasLastTokenQuoted;
    }

    private boolean wasLastTokenQuoted;

    private ArrNode parseArray() {
        consume('[');
        List<Node> elements = new ArrayList<>();
        while (true) {
            skipWhitespaceAndComments(true);
            if (isEof()) {
                throw error("Unterminated array, expected ']'");
            }
            if (peek() == ']') {
                advance();
                return new ArrNode(elements);
            }
            elements.add(parseValue());
            skipHorizontalWhitespaceAndComments();
            if (!isEof()) {
                char c = peek();
                if (c == ',' || c == '\n' || c == '\r') {
                    advance();
                } else if (c == ']') {
                    // next loop consumes ']'
                } else {
                    throw error("Expected ',', newline, or ']' in array, found '" + c + "'");
                }
            }
        }
    }

    private SubNode parseSubstitution() {
        int startLine = line;
        int startCol = col;
        consume('$');
        consume('{');
        boolean optional = false;
        if (!isEof() && peek() == '?') {
            optional = true;
            advance();
        }
        skipHorizontalWhitespace();
        List<String> path = parsePath();
        skipHorizontalWhitespace();
        if (isEof() || peek() != '}') {
            throw new HoconParseException("Unterminated substitution, expected '}'", startLine, startCol);
        }
        advance();
        wasLastTokenQuoted = true;
        return new SubNode(path, optional, startLine, startCol);
    }

    private Node parseUnquotedAtom(boolean allowTypedLiterals) {
        StringBuilder sb = new StringBuilder();
        while (!isEof()) {
            char ch = peek();
            if (ch == '\n' || ch == '\r' || ch == ',' || ch == '}' || ch == ']' || ch == '#' || ch == '"') {
                break;
            }
            if (ch == '/' && pos + 1 < length && input.charAt(pos + 1) == '/') {
                break;
            }
            if (ch == '$' && pos + 1 < length && input.charAt(pos + 1) == '{') {
                break;
            }
            sb.append(advance());
        }
        wasLastTokenQuoted = false;
        String raw = sb.toString().trim();
        if (allowTypedLiterals && isNextValueTerminator()) {
            if ("true".equals(raw)) {
                return new LiteralNode(Boolean.TRUE);
            }
            if ("false".equals(raw)) {
                return new LiteralNode(Boolean.FALSE);
            }
            if ("null".equals(raw)) {
                return new LiteralNode(null);
            }
            Number num = tryParseNumber(raw);
            if (num != null) {
                return new LiteralNode(num);
            }
        }
        return new LiteralNode(raw);
    }

    private boolean isNextValueTerminator() {
        if (isEof()) {
            return true;
        }
        char c = peek();
        return c == '\n' || c == '\r' || c == ',' || c == '}' || c == ']' || c == '#'
                || (c == '/' && pos + 1 < length && input.charAt(pos + 1) == '/');
    }

    private static Number tryParseNumber(String s) {
        if (s.isEmpty()) {
            return null;
        }
        char first = s.charAt(0);
        if (!(first == '-' || (first >= '0' && first <= '9'))) {
            return null;
        }
        try {
            if (s.indexOf('.') >= 0 || s.indexOf('e') >= 0 || s.indexOf('E') >= 0) {
                return Double.parseDouble(s);
            }
            return Long.parseLong(s);
        } catch (NumberFormatException e) {
            return null;
        }
    }

    private String parseQuotedString() {
        consume('"');
        StringBuilder sb = new StringBuilder();
        while (!isEof()) {
            char ch = advance();
            if (ch == '"') {
                wasLastTokenQuoted = true;
                return sb.toString();
            }
            if (ch == '\n' || ch == '\r') {
                throw error("Unescaped newline in quoted string");
            }
            if (ch == '\\') {
                if (isEof()) {
                    throw error("Unterminated escape sequence");
                }
                char esc = advance();
                switch (esc) {
                    case '"', '\\', '/' -> sb.append(esc);
                    case 'b' -> sb.append('\b');
                    case 'f' -> sb.append('\f');
                    case 'n' -> sb.append('\n');
                    case 'r' -> sb.append('\r');
                    case 't' -> sb.append('\t');
                    case 'u' -> sb.append((char) parseHex4());
                    default -> throw error("Invalid escape sequence '\\" + esc + "'");
                }
            } else {
                sb.append(ch);
            }
        }
        throw error("Unterminated quoted string");
    }

    private String parseTripleQuotedString() {
        consume('"');
        consume('"');
        consume('"');
        StringBuilder sb = new StringBuilder();
        while (!isEof()) {
            if (peek() == '"' && pos + 2 < length && input.charAt(pos + 1) == '"' && input.charAt(pos + 2) == '"') {
                advance();
                advance();
                advance();
                wasLastTokenQuoted = true;
                return sb.toString();
            }
            sb.append(advance());
        }
        throw error("Unterminated triple-quoted string");
    }

    private int parseHex4() {
        int val = 0;
        for (int i = 0; i < 4; i++) {
            if (isEof()) {
                throw error("Unexpected end of input in unicode escape");
            }
            int d = Character.digit(advance(), 16);
            if (d < 0) {
                throw error("Invalid hex digit in unicode escape");
            }
            val = (val << 4) | d;
        }
        return val;
    }

    // --- Whitespace & Comments ---

    private void skipWhitespaceAndComments(boolean skipNewlines) {
        while (!isEof()) {
            char ch = peek();
            if (ch == ' ' || ch == '\t' || ch == '\uFEFF') {
                advance();
            } else if (skipNewlines && (ch == '\n' || ch == '\r')) {
                advance();
            } else if (ch == '#') {
                skipToEndOfLine();
            } else if (ch == '/' && pos + 1 < length && input.charAt(pos + 1) == '/') {
                skipToEndOfLine();
            } else {
                break;
            }
        }
    }

    private void skipHorizontalWhitespaceAndComments() {
        skipWhitespaceAndComments(false);
    }

    private void skipHorizontalWhitespace() {
        while (!isEof() && (peek() == ' ' || peek() == '\t')) {
            advance();
        }
    }

    private void skipToEndOfLine() {
        while (!isEof()) {
            char ch = peek();
            if (ch == '\n' || ch == '\r') {
                break;
            }
            advance();
        }
    }

    private boolean isEof() {
        return pos >= length;
    }

    private char peek() {
        return input.charAt(pos);
    }

    private char advance() {
        char ch = input.charAt(pos++);
        if (ch == '\n') {
            line++;
            col = 1;
        } else {
            col++;
        }
        return ch;
    }

    private void consume(char expected) {
        if (isEof() || peek() != expected) {
            throw error("Expected '" + expected + "'");
        }
        advance();
    }

    private HoconParseException error(String message) {
        return new HoconParseException(message, line, col);
    }

    // --- Substitution Resolver ---

    private static final class Resolver {
        private final ObjNode root;
        private final Map<String, ?> externalVars;

        Resolver(ObjNode root, Map<String, ?> externalVars) {
            this.root = root;
            this.externalVars = externalVars;
        }

        Object resolve(Node node, Set<String> activePaths) {
            if (node instanceof LiteralNode lit) {
                return lit.value();
            }
            if (node instanceof ObjNode obj) {
                Map<String, Object> result = new LinkedHashMap<>();
                for (Map.Entry<String, Node> entry : obj.entries.entrySet()) {
                    Object val = resolve(entry.getValue(), activePaths);
                    if (val != OMIT) {
                        result.put(entry.getKey(), val);
                    }
                }
                return result;
            }
            if (node instanceof ArrNode arr) {
                List<Object> list = new ArrayList<>();
                for (Node elem : arr.elements()) {
                    Object val = resolve(elem, activePaths);
                    if (val != OMIT) {
                        list.add(val);
                    }
                }
                return list;
            }
            if (node instanceof FallbackNode fb) {
                Object overrideVal = resolve(fb.override(), activePaths);
                if (overrideVal != OMIT) {
                    return overrideVal;
                }
                return resolve(fb.previous(), activePaths);
            }
            if (node instanceof SubNode sub) {
                return resolveSub(sub, activePaths);
            }
            if (node instanceof ConcatNode concat) {
                StringBuilder sb = new StringBuilder();
                for (Node part : concat.parts()) {
                    Object val = resolve(part, activePaths);
                    if (val != OMIT && val != null) {
                        sb.append(val);
                    }
                }
                return sb.toString();
            }
            throw new HoconParseException("Unknown AST node: " + node);
        }

        private Object resolveSub(SubNode sub, Set<String> activePaths) {
            String key = String.join(".", sub.path());
            if (!activePaths.add(key)) {
                throw new HoconParseException("Cyclic substitution detected for '${" + key + "}'", sub.line(), sub.col());
            }
            try {
                Node target = lookupInRoot(sub.path());
                if (target != null) {
                    Object resolved = resolve(target, activePaths);
                    if (resolved != OMIT) {
                        return resolved;
                    }
                }
                Object ext = lookupExternal(sub.path(), key);
                if (ext != OMIT) {
                    return ext;
                }
                if (sub.optional()) {
                    return OMIT;
                }
                throw new HoconParseException("Could not resolve substitution '${" + key + "}'", sub.line(), sub.col());
            } finally {
                activePaths.remove(key);
            }
        }

        private Node lookupInRoot(List<String> path) {
            Node current = root;
            for (String segment : path) {
                if (current instanceof ObjNode obj) {
                    current = obj.entries.get(segment);
                    if (current == null) {
                        return null;
                    }
                } else {
                    return null;
                }
            }
            return current;
        }

        private Object lookupExternal(List<String> path, String fullKey) {
            if (externalVars.containsKey(fullKey)) {
                return externalVars.get(fullKey);
            }
            Object current = externalVars;
            for (String seg : path) {
                if (current instanceof Map<?, ?> map && map.containsKey(seg)) {
                    current = map.get(seg);
                } else {
                    return OMIT;
                }
            }
            return current;
        }
    }
}
