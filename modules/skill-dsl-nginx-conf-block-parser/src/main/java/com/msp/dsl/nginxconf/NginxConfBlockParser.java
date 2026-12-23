package com.msp.dsl.nginxconf;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/**
 * Recursive-descent parser for Nginx configuration files supporting nested blocks,
 * simple directives, quoted strings, and {@code #} comments.
 */
public final class NginxConfBlockParser {

    public record Directive(String name, List<String> args, List<Directive> children) {
        public boolean isBlock() {
            return children != null;
        }

        public List<Directive> findByName(String targetName) {
            if (children == null) {
                return List.of();
            }
            return children.stream().filter(d -> d.name().equals(targetName)).toList();
        }
    }

    private final List<String> tokens;
    private int pos = 0;

    private NginxConfBlockParser(List<String> tokens) {
        this.tokens = tokens;
    }

    public static Directive parse(String configText) {
        Objects.requireNonNull(configText, "configText must not be null");
        List<String> tokens = tokenize(configText);
        NginxConfBlockParser parser = new NginxConfBlockParser(tokens);
        List<Directive> rootChildren = parser.parseBlockBody(false);
        return new Directive("root", List.of(), List.copyOf(rootChildren));
    }

    private List<Directive> parseBlockBody(boolean expectClosingBrace) {
        List<Directive> list = new ArrayList<>();
        while (pos < tokens.size()) {
            String tok = tokens.get(pos);
            if ("}".equals(tok)) {
                if (!expectClosingBrace) {
                    throw new IllegalArgumentException("Unexpected closing brace '}'");
                }
                pos++;
                return list;
            }
            if (";".equals(tok) || "{".equals(tok)) {
                throw new IllegalArgumentException("Unexpected token: " + tok);
            }
            String name = tokens.get(pos++);
            List<String> args = new ArrayList<>();
            while (pos < tokens.size()) {
                String next = tokens.get(pos);
                if (";".equals(next)) {
                    pos++;
                    list.add(new Directive(name, List.copyOf(args), null));
                    break;
                } else if ("{".equals(next)) {
                    pos++;
                    List<Directive> children = parseBlockBody(true);
                    list.add(new Directive(name, List.copyOf(args), List.copyOf(children)));
                    break;
                } else if ("}".equals(next)) {
                    throw new IllegalArgumentException("Missing ';' before '}' for directive: " + name);
                } else {
                    args.add(next);
                    pos++;
                }
            }
        }
        if (expectClosingBrace) {
            throw new IllegalArgumentException("Unclosed block: expected '}'");
        }
        return list;
    }

    private static List<String> tokenize(String src) {
        List<String> out = new ArrayList<>();
        int i = 0;
        int n = src.length();
        while (i < n) {
            char c = src.charAt(i);
            if (Character.isWhitespace(c)) {
                i++;
            } else if (c == '#') {
                while (i < n && src.charAt(i) != '\n') i++;
            } else if (c == '{' || c == '}' || c == ';') {
                out.add(String.valueOf(c));
                i++;
            } else if (c == '"' || c == '\'') {
                char quote = c;
                i++;
                StringBuilder sb = new StringBuilder();
                while (i < n && src.charAt(i) != quote) {
                    if (src.charAt(i) == '\\' && i + 1 < n) {
                        i++;
                    }
                    sb.append(src.charAt(i++));
                }
                if (i >= n) {
                    throw new IllegalArgumentException("Unterminated quoted string");
                }
                i++;
                out.add(sb.toString());
            } else {
                StringBuilder sb = new StringBuilder();
                while (i < n && !Character.isWhitespace(src.charAt(i))
                        && src.charAt(i) != '{' && src.charAt(i) != '}' && src.charAt(i) != ';' && src.charAt(i) != '#') {
                    sb.append(src.charAt(i++));
                }
                out.add(sb.toString());
            }
        }
        return out;
    }
}
