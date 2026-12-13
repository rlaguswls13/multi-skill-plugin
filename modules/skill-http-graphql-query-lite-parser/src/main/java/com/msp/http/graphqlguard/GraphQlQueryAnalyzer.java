package com.msp.http.graphqlguard;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

/**
 * Lightweight zero-dependency GraphQL query lexer and static analyzer that computes
 * nesting depth, selection field count, alias count, and query complexity cost
 * to reject DoS queries before execution.
 */
public final class GraphQlQueryAnalyzer {

    private GraphQlQueryAnalyzer() {
    }

    /** Analyzes a GraphQL query document using default field weights. */
    public static GraphQlQueryMetrics analyze(String query) {
        return analyze(query, GraphQlGuardPolicy.defaults());
    }

    /** Analyzes a GraphQL query document using the field weights and alias cost in {@code policy}. */
    public static GraphQlQueryMetrics analyze(String query, GraphQlGuardPolicy policy) {
        Objects.requireNonNull(policy, "policy");
        if (query == null || query.isBlank()) {
            throw new IllegalArgumentException("GraphQL query must not be null or blank");
        }
        List<Token> tokens = tokenize(query);
        Parser parser = new Parser(tokens);
        Document doc = parser.parseDocument();
        return computeMetrics(doc, policy);
    }

    /** Evaluates a GraphQL query against {@link GraphQlGuardPolicy#defaults()}. */
    public static GraphQlGuardDecision evaluate(String query) {
        return evaluate(query, GraphQlGuardPolicy.defaults());
    }

    /** Evaluates a GraphQL query against {@code policy}, rejecting syntax errors, cycles, or threshold breaches. */
    public static GraphQlGuardDecision evaluate(String query, GraphQlGuardPolicy policy) {
        Objects.requireNonNull(policy, "policy");
        if (query == null || query.isBlank()) {
            return GraphQlGuardDecision.reject(List.of("EMPTY_QUERY"), GraphQlQueryMetrics.EMPTY);
        }
        if (query.length() > policy.maxQueryLength()) {
            return GraphQlGuardDecision.reject(
                    List.of("MAX_QUERY_LENGTH_EXCEEDED: " + query.length() + " > " + policy.maxQueryLength()),
                    GraphQlQueryMetrics.EMPTY
            );
        }

        GraphQlQueryMetrics metrics;
        try {
            metrics = analyze(query, policy);
        } catch (IllegalArgumentException e) {
            return GraphQlGuardDecision.reject(List.of("SYNTAX_ERROR: " + e.getMessage()), GraphQlQueryMetrics.EMPTY);
        }

        List<String> violations = new ArrayList<>();
        if (metrics.maxDepth() > policy.maxDepth()) {
            violations.add("MAX_DEPTH_EXCEEDED: " + metrics.maxDepth() + " > " + policy.maxDepth());
        }
        if (metrics.fieldCount() > policy.maxFields()) {
            violations.add("MAX_FIELDS_EXCEEDED: " + metrics.fieldCount() + " > " + policy.maxFields());
        }
        if (metrics.aliasCount() > policy.maxAliases()) {
            violations.add("MAX_ALIASES_EXCEEDED: " + metrics.aliasCount() + " > " + policy.maxAliases());
        }
        if (metrics.complexityCost() > policy.maxComplexity()) {
            violations.add("MAX_COMPLEXITY_EXCEEDED: " + metrics.complexityCost() + " > " + policy.maxComplexity());
        }

        return violations.isEmpty()
                ? GraphQlGuardDecision.allow(metrics)
                : GraphQlGuardDecision.reject(violations, metrics);
    }

    // ==================== Lexer ====================

    private enum TokenType {
        NAME, LBRACE, RBRACE, LPAREN, RPAREN, LBRACKET, RBRACKET,
        COLON, SPREAD, AT, STRING, NUMBER, OTHER, EOF
    }

    private record Token(TokenType type, String text) {
    }

    private static List<Token> tokenize(String src) {
        List<Token> tokens = new ArrayList<>();
        int i = 0;
        int n = src.length();

        while (i < n) {
            char c = src.charAt(i);
            // Whitespace or comma (insignificant in GraphQL)
            if (c == ' ' || c == '\t' || c == '\r' || c == '\n' || c == ',' || c == '\uFEFF') {
                i++;
                continue;
            }
            // Comment
            if (c == '#') {
                while (i < n && src.charAt(i) != '\n' && src.charAt(i) != '\r') {
                    i++;
                }
                continue;
            }
            // Block string """..."""
            if (c == '"' && i + 2 < n && src.charAt(i + 1) == '"' && src.charAt(i + 2) == '"') {
                i += 3;
                boolean closed = false;
                while (i < n) {
                    if (src.charAt(i) == '\\' && i + 3 < n
                            && src.charAt(i + 1) == '"' && src.charAt(i + 2) == '"' && src.charAt(i + 3) == '"') {
                        i += 4;
                        continue;
                    }
                    if (src.charAt(i) == '"' && i + 2 < n
                            && src.charAt(i + 1) == '"' && src.charAt(i + 2) == '"') {
                        i += 3;
                        closed = true;
                        break;
                    }
                    i++;
                }
                if (!closed) {
                    throw new IllegalArgumentException("Unterminated block string literal");
                }
                tokens.add(new Token(TokenType.STRING, "\"\"\""));
                continue;
            }
            // Single-line string "..."
            if (c == '"') {
                i++;
                boolean closed = false;
                while (i < n) {
                    char sc = src.charAt(i);
                    if (sc == '\\') {
                        i += 2;
                        continue;
                    }
                    if (sc == '\n' || sc == '\r') {
                        throw new IllegalArgumentException("Unterminated string literal before newline");
                    }
                    if (sc == '"') {
                        i++;
                        closed = true;
                        break;
                    }
                    i++;
                }
                if (!closed) {
                    throw new IllegalArgumentException("Unterminated string literal");
                }
                tokens.add(new Token(TokenType.STRING, "\"\""));
                continue;
            }
            // Spread ...
            if (c == '.') {
                if (i + 2 < n && src.charAt(i + 1) == '.' && src.charAt(i + 2) == '.') {
                    tokens.add(new Token(TokenType.SPREAD, "..."));
                    i += 3;
                    continue;
                }
                throw new IllegalArgumentException("Unexpected '.' at index " + i);
            }
            // Punctuators
            switch (c) {
                case '{' -> { tokens.add(new Token(TokenType.LBRACE, "{")); i++; continue; }
                case '}' -> { tokens.add(new Token(TokenType.RBRACE, "}")); i++; continue; }
                case '(' -> { tokens.add(new Token(TokenType.LPAREN, "(")); i++; continue; }
                case ')' -> { tokens.add(new Token(TokenType.RPAREN, ")")); i++; continue; }
                case '[' -> { tokens.add(new Token(TokenType.LBRACKET, "[")); i++; continue; }
                case ']' -> { tokens.add(new Token(TokenType.RBRACKET, "]")); i++; continue; }
                case ':' -> { tokens.add(new Token(TokenType.COLON, ":")); i++; continue; }
                case '@' -> { tokens.add(new Token(TokenType.AT, "@")); i++; continue; }
                case '$', '=', '!', '&', '|' -> {
                    tokens.add(new Token(TokenType.OTHER, String.valueOf(c)));
                    i++;
                    continue;
                }
                default -> { /* fall through */ }
            }
            // Name
            if (isNameStart(c)) {
                int start = i++;
                while (i < n && isNameContinue(src.charAt(i))) {
                    i++;
                }
                tokens.add(new Token(TokenType.NAME, src.substring(start, i)));
                continue;
            }
            // Number
            if (c == '-' || (c >= '0' && c <= '9')) {
                int start = i++;
                while (i < n && (Character.isDigit(src.charAt(i)) || src.charAt(i) == '.'
                        || src.charAt(i) == 'e' || src.charAt(i) == 'E'
                        || src.charAt(i) == '+' || src.charAt(i) == '-')) {
                    i++;
                }
                tokens.add(new Token(TokenType.NUMBER, src.substring(start, i)));
                continue;
            }
            throw new IllegalArgumentException("Unexpected character '" + c + "' at index " + i);
        }

        tokens.add(new Token(TokenType.EOF, ""));
        return tokens;
    }

    private static boolean isNameStart(char c) {
        return c == '_' || (c >= 'A' && c <= 'Z') || (c >= 'a' && c <= 'z');
    }

    private static boolean isNameContinue(char c) {
        return isNameStart(c) || (c >= '0' && c <= '9');
    }

    // ==================== Lightweight AST ====================

    private record Document(List<SelectionSet> operations, Map<String, SelectionSet> fragments) {
    }

    private record SelectionSet(List<Selection> selections) {
    }

    private sealed interface Selection permits FieldNode, InlineFragmentNode, FragmentSpreadNode {
    }

    private record FieldNode(String fieldName, boolean aliased, SelectionSet subSelection) implements Selection {
    }

    private record InlineFragmentNode(SelectionSet subSelection) implements Selection {
    }

    private record FragmentSpreadNode(String fragmentName) implements Selection {
    }

    // ==================== Parser ====================

    private static final class Parser {
        private final List<Token> tokens;
        private int pos = 0;

        Parser(List<Token> tokens) {
            this.tokens = tokens;
        }

        Document parseDocument() {
            List<SelectionSet> operations = new ArrayList<>();
            Map<String, SelectionSet> fragments = new HashMap<>();

            while (peek().type() != TokenType.EOF) {
                Token t = peek();
                if (t.type() == TokenType.LBRACE) {
                    operations.add(parseSelectionSet());
                } else if (t.type() == TokenType.NAME && isOperationType(t.text())) {
                    advance(); // query / mutation / subscription
                    if (peek().type() == TokenType.NAME) {
                        advance(); // optional operation name
                    }
                    if (peek().type() == TokenType.LPAREN) {
                        skipBalanced(TokenType.LPAREN, TokenType.RPAREN);
                    }
                    skipDirectives();
                    operations.add(parseSelectionSet());
                } else if (t.type() == TokenType.NAME && "fragment".equals(t.text())) {
                    advance();
                    Token fragName = expect(TokenType.NAME, "fragment name");
                    Token onKw = expect(TokenType.NAME, "'on' keyword");
                    if (!"on".equals(onKw.text())) {
                        throw new IllegalArgumentException("Expected 'on' in fragment definition, got: " + onKw.text());
                    }
                    expect(TokenType.NAME, "type condition");
                    skipDirectives();
                    SelectionSet body = parseSelectionSet();
                    fragments.put(fragName.text(), body);
                } else {
                    throw new IllegalArgumentException("Unexpected token at top level: " + t.text());
                }
            }

            if (operations.isEmpty() && fragments.isEmpty()) {
                throw new IllegalArgumentException("GraphQL document contains no executable definitions");
            }
            return new Document(operations, fragments);
        }

        private SelectionSet parseSelectionSet() {
            expect(TokenType.LBRACE, "'{'");
            List<Selection> selections = new ArrayList<>();
            while (peek().type() != TokenType.RBRACE) {
                if (peek().type() == TokenType.EOF) {
                    throw new IllegalArgumentException("Unclosed selection set '{'");
                }
                if (peek().type() == TokenType.SPREAD) {
                    advance(); // ...
                    if (peek().type() == TokenType.NAME && "on".equals(peek().text())) {
                        advance(); // on
                        expect(TokenType.NAME, "inline fragment type condition");
                        skipDirectives();
                        selections.add(new InlineFragmentNode(parseSelectionSet()));
                    } else if (peek().type() == TokenType.AT || peek().type() == TokenType.LBRACE) {
                        skipDirectives();
                        selections.add(new InlineFragmentNode(parseSelectionSet()));
                    } else {
                        Token fragName = expect(TokenType.NAME, "fragment spread name");
                        skipDirectives();
                        selections.add(new FragmentSpreadNode(fragName.text()));
                    }
                } else {
                    Token first = expect(TokenType.NAME, "field name or alias");
                    boolean aliased = false;
                    String fieldName = first.text();
                    if (peek().type() == TokenType.COLON) {
                        advance(); // :
                        Token actual = expect(TokenType.NAME, "aliased field name");
                        aliased = true;
                        fieldName = actual.text();
                    }
                    if (peek().type() == TokenType.LPAREN) {
                        skipBalanced(TokenType.LPAREN, TokenType.RPAREN);
                    }
                    skipDirectives();
                    SelectionSet sub = peek().type() == TokenType.LBRACE ? parseSelectionSet() : null;
                    selections.add(new FieldNode(fieldName, aliased, sub));
                }
            }
            expect(TokenType.RBRACE, "'}'");
            if (selections.isEmpty()) {
                throw new IllegalArgumentException("Empty selection set '{}'");
            }
            return new SelectionSet(selections);
        }

        private void skipDirectives() {
            while (peek().type() == TokenType.AT) {
                advance(); // @
                expect(TokenType.NAME, "directive name");
                if (peek().type() == TokenType.LPAREN) {
                    skipBalanced(TokenType.LPAREN, TokenType.RPAREN);
                }
            }
        }

        private void skipBalanced(TokenType open, TokenType close) {
            expect(open, open.name());
            int depth = 1;
            while (depth > 0) {
                Token t = peek();
                if (t.type() == TokenType.EOF) {
                    throw new IllegalArgumentException("Unclosed " + open + " block");
                }
                advance();
                if (t.type() == open) {
                    depth++;
                } else if (t.type() == close) {
                    depth--;
                }
            }
        }

        private static boolean isOperationType(String name) {
            return "query".equals(name) || "mutation".equals(name) || "subscription".equals(name);
        }

        private Token peek() {
            return tokens.get(pos);
        }

        private Token advance() {
            return tokens.get(pos++);
        }

        private Token expect(TokenType expected, String desc) {
            Token t = peek();
            if (t.type() != expected) {
                throw new IllegalArgumentException("Expected " + desc + " but found '" + t.text() + "'");
            }
            return advance();
        }
    }

    // ==================== Metrics Accumulator ====================

    private static final class Accumulator {
        int maxDepth = 0;
        int fieldCount = 0;
        int aliasCount = 0;
        int complexityCost = 0;
    }

    private static GraphQlQueryMetrics computeMetrics(Document doc, GraphQlGuardPolicy policy) {
        Accumulator acc = new Accumulator();
        for (SelectionSet op : doc.operations()) {
            walkSelectionSet(op, 1, doc.fragments(), new HashSet<>(), policy, acc);
        }
        return new GraphQlQueryMetrics(
                acc.maxDepth,
                acc.fieldCount,
                acc.aliasCount,
                acc.complexityCost,
                doc.operations().size(),
                doc.fragments().size()
        );
    }

    private static void walkSelectionSet(
            SelectionSet set,
            int currentDepth,
            Map<String, SelectionSet> fragments,
            Set<String> activeFragments,
            GraphQlGuardPolicy policy,
            Accumulator acc
    ) {
        if (currentDepth > acc.maxDepth) {
            acc.maxDepth = currentDepth;
        }
        for (Selection sel : set.selections()) {
            if (sel instanceof FieldNode field) {
                acc.fieldCount++;
                acc.complexityCost += policy.weightForField(field.fieldName());
                if (field.aliased()) {
                    acc.aliasCount++;
                    acc.complexityCost += policy.aliasCost();
                }
                if (field.subSelection() != null) {
                    walkSelectionSet(field.subSelection(), currentDepth + 1, fragments, activeFragments, policy, acc);
                }
            } else if (sel instanceof InlineFragmentNode inlineFrag) {
                walkSelectionSet(inlineFrag.subSelection(), currentDepth, fragments, activeFragments, policy, acc);
            } else if (sel instanceof FragmentSpreadNode spread) {
                SelectionSet target = fragments.get(spread.fragmentName());
                if (target != null) {
                    if (!activeFragments.add(spread.fragmentName())) {
                        throw new IllegalArgumentException("Cyclic fragment spread detected: " + spread.fragmentName());
                    }
                    try {
                        walkSelectionSet(target, currentDepth, fragments, activeFragments, policy, acc);
                    } finally {
                        activeFragments.remove(spread.fragmentName());
                    }
                }
            }
        }
    }
}
