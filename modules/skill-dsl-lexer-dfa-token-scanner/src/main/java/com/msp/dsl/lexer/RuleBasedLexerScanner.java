package com.msp.dsl.lexer;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Longest-match rule-based lexical scanner with line/column tracking and skippable rules (Pure Java 21).
 */
public final class RuleBasedLexerScanner {

    public record TokenRule(String type, Pattern pattern, boolean skip) {
        public TokenRule(String type, String regex, boolean skip) {
            this(Objects.requireNonNull(type, "type"), Pattern.compile(Objects.requireNonNull(regex, "regex")), skip);
        }
    }

    public record Token(String type, String lexeme, int line, int column, int offset) {
    }

    private final List<TokenRule> rules;

    public RuleBasedLexerScanner(List<TokenRule> rules) {
        this.rules = List.copyOf(Objects.requireNonNull(rules, "rules"));
    }

    public List<Token> tokenize(String input) {
        Objects.requireNonNull(input, "input");
        List<Token> tokens = new ArrayList<>();
        int pos = 0;
        int line = 1;
        int col = 1;
        int len = input.length();

        while (pos < len) {
            TokenRule bestRule = null;
            int bestEnd = -1;
            for (TokenRule rule : rules) {
                Matcher m = rule.pattern().matcher(input);
                m.region(pos, len);
                if (m.lookingAt() && m.end() > pos) {
                    if (m.end() > bestEnd) {
                        bestEnd = m.end();
                        bestRule = rule;
                    }
                }
            }
            if (bestRule == null) {
                throw new IllegalArgumentException("Unexpected character '" + input.charAt(pos)
                        + "' at line " + line + ", col " + col);
            }
            String lexeme = input.substring(pos, bestEnd);
            if (!bestRule.skip()) {
                tokens.add(new Token(bestRule.type(), lexeme, line, col, pos));
            }
            for (int i = 0; i < lexeme.length(); i++) {
                if (lexeme.charAt(i) == '\n') { line++; col = 1; }
                else col++;
            }
            pos = bestEnd;
        }
        return List.copyOf(tokens);
    }
}
