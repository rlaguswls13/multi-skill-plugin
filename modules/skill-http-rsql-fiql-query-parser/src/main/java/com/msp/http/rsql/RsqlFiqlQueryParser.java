package com.msp.http.rsql;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * Pure Java 21 RSQL / FIQL REST filter query parser and in-memory AST evaluator.
 * Supports {@code ;} (AND), {@code ,} (OR), parentheses {@code (...)}, and comparison operators
 * {@code ==}, {@code !=}, {@code =gt=}, {@code =ge=}, {@code =lt=}, {@code =le=}, {@code =in=}, {@code =out=}.
 */
public final class RsqlFiqlQueryParser {

    public sealed interface Node permits LogicalNode, ComparisonNode {}

    public enum LogicalOp { AND, OR }

    public record LogicalNode(LogicalOp op, List<Node> children) implements Node {
        public LogicalNode { children = List.copyOf(children); }
    }

    public record ComparisonNode(String selector, String operator, List<String> arguments) implements Node {
        public ComparisonNode { arguments = List.copyOf(arguments); }
    }

    private final String input;
    private int pos;

    private RsqlFiqlQueryParser(String input) {
        this.input = input;
    }

    public static Node parse(String query) {
        Objects.requireNonNull(query, "query");
        String trimmed = query.trim();
        if (trimmed.isEmpty()) {
            throw new IllegalArgumentException("RSQL query must not be blank");
        }
        RsqlFiqlQueryParser parser = new RsqlFiqlQueryParser(trimmed);
        Node node = parser.parseOr();
        parser.skipWs();
        if (parser.pos != parser.input.length()) {
            throw new IllegalArgumentException("Unexpected trailing characters at pos " + parser.pos);
        }
        return node;
    }

    public static boolean evaluate(Node node, Map<String, Object> record) {
        Objects.requireNonNull(node, "node");
        Objects.requireNonNull(record, "record");
        if (node instanceof LogicalNode ln) {
            if (ln.op() == LogicalOp.AND) {
                for (Node c : ln.children()) if (!evaluate(c, record)) return false;
                return true;
            } else {
                for (Node c : ln.children()) if (evaluate(c, record)) return true;
                return false;
            }
        }
        ComparisonNode cn = (ComparisonNode) node;
        Object rawVal = record.get(cn.selector());
        String actual = rawVal == null ? null : String.valueOf(rawVal);
        String arg0 = cn.arguments().isEmpty() ? null : cn.arguments().get(0);
        return switch (cn.operator()) {
            case "==" -> matchesWildcard(actual, arg0);
            case "!=" -> !matchesWildcard(actual, arg0);
            case "=in=" -> actual != null && cn.arguments().contains(actual);
            case "=out=" -> actual == null || !cn.arguments().contains(actual);
            case "=gt=", "=ge=", "=lt=", "=le=" -> compareValues(actual, arg0, cn.operator());
            default -> throw new IllegalArgumentException("Unsupported RSQL operator: " + cn.operator());
        };
    }

    private static boolean matchesWildcard(String actual, String pattern) {
        if (actual == null || pattern == null) return Objects.equals(actual, pattern);
        if (!pattern.contains("*")) return actual.equals(pattern);
        StringBuilder regex = new StringBuilder("^");
        for (int i = 0; i < pattern.length(); i++) {
            char c = pattern.charAt(i);
            if (c == '*') regex.append(".*");
            else regex.append("\\Q").append(c).append("\\E");
        }
        regex.append("$");
        return actual.matches(regex.toString());
    }

    private static boolean compareValues(String actual, String target, String op) {
        if (actual == null || target == null) return false;
        int cmp;
        try {
            cmp = Double.compare(Double.parseDouble(actual), Double.parseDouble(target));
        } catch (NumberFormatException e) {
            cmp = actual.compareTo(target);
        }
        return switch (op) {
            case "=gt=" -> cmp > 0;
            case "=ge=" -> cmp >= 0;
            case "=lt=" -> cmp < 0;
            case "=le=" -> cmp <= 0;
            default -> false;
        };
    }

    private Node parseOr() {
        List<Node> terms = new ArrayList<>();
        terms.add(parseAnd());
        while (true) {
            skipWs();
            if (peek(',')) {
                pos++;
                terms.add(parseAnd());
            } else break;
        }
        return terms.size() == 1 ? terms.get(0) : new LogicalNode(LogicalOp.OR, terms);
    }

    private Node parseAnd() {
        List<Node> factors = new ArrayList<>();
        factors.add(parseConstraint());
        while (true) {
            skipWs();
            if (peek(';')) {
                pos++;
                factors.add(parseConstraint());
            } else break;
        }
        return factors.size() == 1 ? factors.get(0) : new LogicalNode(LogicalOp.AND, factors);
    }

    private Node parseConstraint() {
        skipWs();
        if (peek('(')) {
            pos++;
            Node inner = parseOr();
            skipWs();
            if (!peek(')')) throw new IllegalArgumentException("Missing closing ')' at pos " + pos);
            pos++;
            return inner;
        }
        String selector = readSelector();
        String operator = readOperator();
        List<String> args = readArguments();
        return new ComparisonNode(selector, operator, args);
    }

    private String readSelector() {
        skipWs();
        int start = pos;
        while (pos < input.length()) {
            char c = input.charAt(pos);
            if (Character.isLetterOrDigit(c) || c == '_' || c == '-' || c == '.') pos++;
            else break;
        }
        if (pos == start) throw new IllegalArgumentException("Expected selector at pos " + pos);
        return input.substring(start, pos);
    }

    private String readOperator() {
        skipWs();
        if (input.startsWith("==", pos) || input.startsWith("!=", pos)) {
            String op = input.substring(pos, pos + 2);
            pos += 2;
            return op;
        }
        if (peek('=')) {
            int end = input.indexOf('=', pos + 1);
            if (end > pos + 1) {
                String op = input.substring(pos, end + 1);
                pos = end + 1;
                return op;
            }
        }
        throw new IllegalArgumentException("Expected RSQL operator at pos " + pos);
    }

    private List<String> readArguments() {
        skipWs();
        List<String> args = new ArrayList<>();
        if (peek('(')) {
            pos++;
            while (true) {
                args.add(readSingleArg());
                skipWs();
                if (peek(',')) {
                    pos++;
                } else if (peek(')')) {
                    pos++;
                    break;
                } else {
                    throw new IllegalArgumentException("Expected ',' or ')' in argument list at pos " + pos);
                }
            }
        } else {
            args.add(readSingleArg());
        }
        return args;
    }

    private String readSingleArg() {
        skipWs();
        if (pos < input.length() && (input.charAt(pos) == '"' || input.charAt(pos) == '\'')) {
            char quote = input.charAt(pos++);
            StringBuilder sb = new StringBuilder();
            while (pos < input.length()) {
                char c = input.charAt(pos++);
                if (c == '\\' && pos < input.length()) sb.append(input.charAt(pos++));
                else if (c == quote) return sb.toString();
                else sb.append(c);
            }
            throw new IllegalArgumentException("Unterminated quoted argument");
        }
        int start = pos;
        while (pos < input.length()) {
            char c = input.charAt(pos);
            if (c == ';' || c == ',' || c == ')' || Character.isWhitespace(c)) break;
            pos++;
        }
        if (pos == start) throw new IllegalArgumentException("Expected argument value at pos " + pos);
        return input.substring(start, pos);
    }

    private void skipWs() {
        while (pos < input.length() && Character.isWhitespace(input.charAt(pos))) pos++;
    }

    private boolean peek(char c) {
        return pos < input.length() && input.charAt(pos) == c;
    }
}
