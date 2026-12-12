package com.msp.test.jsonsnapshot;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

/**
 * Self-contained pure-Java RFC 8259 JSON AST parser and canonical pretty-printer.
 */
final class JsonTree {

    sealed interface Node permits ObjectNode, ArrayNode, StringNode, NumberNode, BooleanNode, NullNode {
        String typeName();
        String compactDisplay();
    }

    record ObjectNode(Map<String, Node> fields) implements Node {
        @Override
        public String typeName() {
            return "object";
        }

        @Override
        public String compactDisplay() {
            return "{...(" + fields.size() + " keys)}";
        }
    }

    record ArrayNode(List<Node> elements) implements Node {
        @Override
        public String typeName() {
            return "array";
        }

        @Override
        public String compactDisplay() {
            return "[...(" + elements.size() + " items)]";
        }
    }

    record StringNode(String value) implements Node {
        @Override
        public String typeName() {
            return "string";
        }

        @Override
        public String compactDisplay() {
            return quote(value);
        }
    }

    record NumberNode(BigDecimal value, String raw) implements Node {
        @Override
        public String typeName() {
            return "number";
        }

        @Override
        public String compactDisplay() {
            return raw;
        }
    }

    record BooleanNode(boolean value) implements Node {
        @Override
        public String typeName() {
            return "boolean";
        }

        @Override
        public String compactDisplay() {
            return Boolean.toString(value);
        }
    }

    record NullNode() implements Node {
        static final NullNode INSTANCE = new NullNode();

        @Override
        public String typeName() {
            return "null";
        }

        @Override
        public String compactDisplay() {
            return "null";
        }
    }

    private final String src;
    private int pos;

    private JsonTree(String src) {
        this.src = src;
        this.pos = 0;
    }

    static Node parse(String json) {
        if (json == null || json.isBlank()) {
            throw new IllegalArgumentException("JSON input must not be null or blank");
        }
        JsonTree parser = new JsonTree(json);
        parser.skipWhitespace();
        Node root = parser.parseValue();
        parser.skipWhitespace();
        if (parser.pos != parser.src.length()) {
            throw new IllegalArgumentException("Unexpected trailing character at index " + parser.pos + ": '" + parser.src.charAt(parser.pos) + "'");
        }
        return root;
    }

    static String formatPretty(Node node) {
        StringBuilder sb = new StringBuilder();
        writePretty(node, sb, 0);
        sb.append('\n');
        return sb.toString();
    }

    private static void writePretty(Node node, StringBuilder sb, int indent) {
        if (node instanceof ObjectNode obj) {
            if (obj.fields().isEmpty()) {
                sb.append("{}");
                return;
            }
            Map<String, Node> sorted = new TreeMap<>(obj.fields());
            sb.append("{\n");
            int count = 0;
            for (Map.Entry<String, Node> entry : sorted.entrySet()) {
                appendIndent(sb, indent + 2);
                sb.append(quote(entry.getKey())).append(": ");
                writePretty(entry.getValue(), sb, indent + 2);
                if (++count < sorted.size()) {
                    sb.append(',');
                }
                sb.append('\n');
            }
            appendIndent(sb, indent);
            sb.append('}');
        } else if (node instanceof ArrayNode arr) {
            if (arr.elements().isEmpty()) {
                sb.append("[]");
                return;
            }
            sb.append("[\n");
            for (int i = 0; i < arr.elements().size(); i++) {
                appendIndent(sb, indent + 2);
                writePretty(arr.elements().get(i), sb, indent + 2);
                if (i + 1 < arr.elements().size()) {
                    sb.append(',');
                }
                sb.append('\n');
            }
            appendIndent(sb, indent);
            sb.append(']');
        } else if (node instanceof StringNode s) {
            sb.append(quote(s.value()));
        } else if (node instanceof NumberNode n) {
            sb.append(n.raw());
        } else if (node instanceof BooleanNode b) {
            sb.append(b.value());
        } else {
            sb.append("null");
        }
    }

    private static void appendIndent(StringBuilder sb, int spaces) {
        for (int i = 0; i < spaces; i++) {
            sb.append(' ');
        }
    }

    static String quote(String value) {
        StringBuilder sb = new StringBuilder(value.length() + 2);
        sb.append('"');
        for (int i = 0; i < value.length(); i++) {
            char c = value.charAt(i);
            switch (c) {
                case '"' -> sb.append("\\\"");
                case '\\' -> sb.append("\\\\");
                case '\b' -> sb.append("\\b");
                case '\f' -> sb.append("\\f");
                case '\n' -> sb.append("\\n");
                case '\r' -> sb.append("\\r");
                case '\t' -> sb.append("\\t");
                default -> {
                    if (c < 0x20) {
                        sb.append(String.format("\\u%04x", (int) c));
                    } else {
                        sb.append(c);
                    }
                }
            }
        }
        sb.append('"');
        return sb.toString();
    }

    private Node parseValue() {
        skipWhitespace();
        if (pos >= src.length()) {
            throw new IllegalArgumentException("Unexpected end of JSON input");
        }
        char c = src.charAt(pos);
        return switch (c) {
            case '{' -> parseObject();
            case '[' -> parseArray();
            case '"' -> new StringNode(parseString());
            case 't' -> parseLiteral("true", new BooleanNode(true));
            case 'f' -> parseLiteral("false", new BooleanNode(false));
            case 'n' -> parseLiteral("null", NullNode.INSTANCE);
            default -> {
                if (c == '-' || (c >= '0' && c <= '9')) {
                    yield parseNumber();
                }
                throw new IllegalArgumentException("Unexpected character at index " + pos + ": '" + c + "'");
            }
        };
    }

    private ObjectNode parseObject() {
        expect('{');
        skipWhitespace();
        Map<String, Node> fields = new LinkedHashMap<>();
        if (peek('}')) {
            pos++;
            return new ObjectNode(Collections.unmodifiableMap(fields));
        }
        while (true) {
            skipWhitespace();
            String key = parseString();
            skipWhitespace();
            expect(':');
            skipWhitespace();
            Node value = parseValue();
            fields.put(key, value);
            skipWhitespace();
            if (peek(',')) {
                pos++;
            } else if (peek('}')) {
                pos++;
                break;
            } else {
                throw new IllegalArgumentException("Expected ',' or '}' in object at index " + pos);
            }
        }
        return new ObjectNode(Collections.unmodifiableMap(fields));
    }

    private ArrayNode parseArray() {
        expect('[');
        skipWhitespace();
        List<Node> elements = new ArrayList<>();
        if (peek(']')) {
            pos++;
            return new ArrayNode(Collections.unmodifiableList(elements));
        }
        while (true) {
            skipWhitespace();
            elements.add(parseValue());
            skipWhitespace();
            if (peek(',')) {
                pos++;
            } else if (peek(']')) {
                pos++;
                break;
            } else {
                throw new IllegalArgumentException("Expected ',' or ']' in array at index " + pos);
            }
        }
        return new ArrayNode(Collections.unmodifiableList(elements));
    }

    private String parseString() {
        expect('"');
        StringBuilder sb = new StringBuilder();
        while (pos < src.length()) {
            char c = src.charAt(pos++);
            if (c == '"') {
                return sb.toString();
            }
            if (c == '\\') {
                if (pos >= src.length()) {
                    throw new IllegalArgumentException("Unterminated escape sequence in JSON string");
                }
                char esc = src.charAt(pos++);
                switch (esc) {
                    case '"' -> sb.append('"');
                    case '\\' -> sb.append('\\');
                    case '/' -> sb.append('/');
                    case 'b' -> sb.append('\b');
                    case 'f' -> sb.append('\f');
                    case 'n' -> sb.append('\n');
                    case 'r' -> sb.append('\r');
                    case 't' -> sb.append('\t');
                    case 'u' -> {
                        if (pos + 4 > src.length()) {
                            throw new IllegalArgumentException("Incomplete unicode escape at index " + pos);
                        }
                        String hex = src.substring(pos, pos + 4);
                        sb.append((char) Integer.parseInt(hex, 16));
                        pos += 4;
                    }
                    default -> throw new IllegalArgumentException("Invalid escape character '\\" + esc + "'");
                }
            } else {
                sb.append(c);
            }
        }
        throw new IllegalArgumentException("Unterminated JSON string");
    }

    private NumberNode parseNumber() {
        int start = pos;
        if (peek('-')) {
            pos++;
        }
        if (pos >= src.length() || !Character.isDigit(src.charAt(pos))) {
            throw new IllegalArgumentException("Invalid number at index " + start);
        }
        while (pos < src.length() && Character.isDigit(src.charAt(pos))) {
            pos++;
        }
        if (peek('.')) {
            pos++;
            if (pos >= src.length() || !Character.isDigit(src.charAt(pos))) {
                throw new IllegalArgumentException("Invalid decimal fraction at index " + start);
            }
            while (pos < src.length() && Character.isDigit(src.charAt(pos))) {
                pos++;
            }
        }
        if (peek('e') || peek('E')) {
            pos++;
            if (peek('+') || peek('-')) {
                pos++;
            }
            if (pos >= src.length() || !Character.isDigit(src.charAt(pos))) {
                throw new IllegalArgumentException("Invalid exponent at index " + start);
            }
            while (pos < src.length() && Character.isDigit(src.charAt(pos))) {
                pos++;
            }
        }
        String raw = src.substring(start, pos);
        return new NumberNode(new BigDecimal(raw), raw);
    }

    private Node parseLiteral(String literal, Node node) {
        if (!src.startsWith(literal, pos)) {
            throw new IllegalArgumentException("Expected '" + literal + "' at index " + pos);
        }
        pos += literal.length();
        return node;
    }

    private void expect(char expected) {
        if (pos >= src.length() || src.charAt(pos) != expected) {
            throw new IllegalArgumentException("Expected '" + expected + "' at index " + pos);
        }
        pos++;
    }

    private boolean peek(char c) {
        return pos < src.length() && src.charAt(pos) == c;
    }

    private void skipWhitespace() {
        while (pos < src.length()) {
            char c = src.charAt(pos);
            if (c == ' ' || c == '\t' || c == '\r' || c == '\n') {
                pos++;
            } else {
                break;
            }
        }
    }
}
