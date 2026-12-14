package com.msp.dsl.boolquery;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;

/**
 * Boolean full-text search query parser (AND, OR, NOT, grouping, quoted phrases, field:term) &amp; AST evaluator (Pure Java 21).
 */
public final class BooleanSearchQueryAst {

    public sealed interface Node permits AndNode, OrNode, NotNode, TermNode {
        boolean matches(String defaultText, Map<String, String> fields);
    }

    public record AndNode(Node left, Node right) implements Node {
        @Override public boolean matches(String t, Map<String, String> f) { return left.matches(t, f) && right.matches(t, f); }
    }

    public record OrNode(Node left, Node right) implements Node {
        @Override public boolean matches(String t, Map<String, String> f) { return left.matches(t, f) || right.matches(t, f); }
    }

    public record NotNode(Node child) implements Node {
        @Override public boolean matches(String t, Map<String, String> f) { return !child.matches(t, f); }
    }

    public record TermNode(String field, String term) implements Node {
        @Override
        public boolean matches(String defaultText, Map<String, String> fields) {
            String target = field == null ? defaultText : fields.getOrDefault(field, "");
            if (target == null) return false;
            return target.toLowerCase(Locale.ROOT).contains(term.toLowerCase(Locale.ROOT));
        }
    }

    private enum TokType { AND, OR, NOT, LPAREN, RPAREN, TERM, EOF }
    private record Tok(TokType type, String field, String text) {}

    private BooleanSearchQueryAst() {
    }

    public static Node parse(String query) {
        Objects.requireNonNull(query, "query");
        List<Tok> tokens = lex(query);
        Parser p = new Parser(tokens);
        Node node = p.parseOr();
        if (p.peek().type() != TokType.EOF) {
            throw new IllegalArgumentException("Unexpected token: " + p.peek().text());
        }
        return node;
    }

    private static List<Tok> lex(String s) {
        List<Tok> out = new ArrayList<>();
        int i = 0, n = s.length();
        while (i < n) {
            char c = s.charAt(i);
            if (Character.isWhitespace(c)) { i++; continue; }
            if (c == '(') { out.add(new Tok(TokType.LPAREN, null, "(")); i++; continue; }
            if (c == ')') { out.add(new Tok(TokType.RPAREN, null, ")")); i++; continue; }
            if (c == '"') {
                int end = s.indexOf('"', i + 1);
                if (end < 0) throw new IllegalArgumentException("Unterminated quote");
                out.add(new Tok(TokType.TERM, null, s.substring(i + 1, end)));
                i = end + 1;
                continue;
            }
            int start = i;
            while (i < n && !Character.isWhitespace(s.charAt(i)) && s.charAt(i) != '(' && s.charAt(i) != ')') i++;
            String word = s.substring(start, i);
            if (word.equals("AND")) out.add(new Tok(TokType.AND, null, word));
            else if (word.equals("OR")) out.add(new Tok(TokType.OR, null, word));
            else if (word.equals("NOT")) out.add(new Tok(TokType.NOT, null, word));
            else {
                int colon = word.indexOf(':');
                if (colon > 0 && colon < word.length() - 1) {
                    out.add(new Tok(TokType.TERM, word.substring(0, colon), word.substring(colon + 1)));
                } else {
                    out.add(new Tok(TokType.TERM, null, word));
                }
            }
        }
        out.add(new Tok(TokType.EOF, null, ""));
        return out;
    }

    private static final class Parser {
        private final List<Tok> tokens;
        private int pos = 0;

        Parser(List<Tok> tokens) { this.tokens = tokens; }
        Tok peek() { return tokens.get(pos); }
        Tok next() { return tokens.get(pos++); }

        Node parseOr() {
            Node left = parseAnd();
            while (peek().type() == TokType.OR) {
                next();
                left = new OrNode(left, parseAnd());
            }
            return left;
        }

        Node parseAnd() {
            Node left = parseNot();
            while (peek().type() == TokType.AND || peek().type() == TokType.TERM
                    || peek().type() == TokType.LPAREN || peek().type() == TokType.NOT) {
                if (peek().type() == TokType.AND) next();
                left = new AndNode(left, parseNot());
            }
            return left;
        }

        Node parseNot() {
            if (peek().type() == TokType.NOT) {
                next();
                return new NotNode(parseNot());
            }
            return parsePrimary();
        }

        Node parsePrimary() {
            Tok t = peek();
            if (t.type() == TokType.LPAREN) {
                next();
                Node inner = parseOr();
                if (next().type() != TokType.RPAREN) throw new IllegalArgumentException("Expected ')'");
                return inner;
            }
            if (t.type() == TokType.TERM) {
                next();
                return new TermNode(t.field(), t.text());
            }
            throw new IllegalArgumentException("Expected term or '(', got: " + t.type());
        }
    }
}
