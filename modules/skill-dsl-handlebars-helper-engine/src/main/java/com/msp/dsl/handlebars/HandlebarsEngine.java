package com.msp.dsl.handlebars;

import com.msp.dsl.handlebars.HandlebarsTemplate.ArgToken;
import com.msp.dsl.handlebars.HandlebarsTemplate.BlockNode;
import com.msp.dsl.handlebars.HandlebarsTemplate.ExprNode;
import com.msp.dsl.handlebars.HandlebarsTemplate.LiteralArg;
import com.msp.dsl.handlebars.HandlebarsTemplate.Node;
import com.msp.dsl.handlebars.HandlebarsTemplate.PathArg;
import com.msp.dsl.handlebars.HandlebarsTemplate.TextNode;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Deque;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * Pure Java 21 lightweight Handlebars template engine supporting HTML-escaped {@code {{var}}},
 * raw {@code {{{var}}}}, nested paths, {@code #if}/{@code else}/{@code #unless}/{@code #each}/{@code #with},
 * {@code @index}/{@code @first}/{@code @last}/{@code @key}, comments {@code {{! ... }}},
 * and custom inline &amp; block helpers.
 */
public final class HandlebarsEngine {

    private final Map<String, HandlebarsHelper> helpers = new LinkedHashMap<>();

    public HandlebarsEngine() {
    }

    /**
     * Registers a custom inline or block helper under {@code name}.
     */
    public HandlebarsEngine registerHelper(String name, HandlebarsHelper helper) {
        Objects.requireNonNull(name, "helper name must not be null");
        Objects.requireNonNull(helper, "helper must not be null");
        if (name.isBlank()) {
            throw new HandlebarsException("Helper name must not be blank");
        }
        helpers.put(name, helper);
        return this;
    }

    /**
     * Compiles a Handlebars template string into a reusable {@link HandlebarsTemplate}.
     */
    public HandlebarsTemplate compile(String template) {
        if (template == null) {
            throw new HandlebarsException("Template must not be null");
        }
        List<Node> rootNodes = parse(template);
        return new HandlebarsTemplate(rootNodes, helpers);
    }

    /**
     * Compiles and immediately renders a Handlebars template.
     */
    public String render(String template, Map<String, ?> context) {
        return compile(template).render(context);
    }

    /**
     * Static convenience helper using a default engine instance.
     */
    public static String renderDefault(String template, Map<String, ?> context) {
        return new HandlebarsEngine().render(template, context);
    }

    private record OpenBlock(
            String name,
            List<ArgToken> args,
            Map<String, ArgToken> hash,
            List<Node> body,
            List<Node> inverse,
            boolean inElse) {
        OpenBlock switchToElse() {
            return new OpenBlock(name, args, hash, body, inverse, true);
        }

        List<Node> currentTarget() {
            return inElse ? inverse : body;
        }
    }

    private List<Node> parse(String template) {
        List<Node> root = new ArrayList<>();
        Deque<OpenBlock> blockStack = new ArrayDeque<>();
        int pos = 0;
        int len = template.length();

        while (pos < len) {
            int openIdx = template.indexOf("{{", pos);
            if (openIdx < 0) {
                if (pos < len) {
                    currentList(root, blockStack).add(new TextNode(template.substring(pos)));
                }
                break;
            }
            if (openIdx > pos) {
                currentList(root, blockStack).add(new TextNode(template.substring(pos, openIdx)));
            }

            // Long comment {{!-- ... --}}
            if (template.startsWith("{{!--", openIdx)) {
                int closeIdx = template.indexOf("--}}", openIdx + 5);
                if (closeIdx < 0) {
                    throw new HandlebarsException("Unclosed comment tag at index " + openIdx);
                }
                pos = closeIdx + 4;
                continue;
            }

            // Triple mustache {{{ ... }}}
            boolean raw = template.startsWith("{{{", openIdx);
            int contentStart = openIdx + (raw ? 3 : 2);
            String closeDelim = raw ? "}}}" : "}}";
            int closeIdx = template.indexOf(closeDelim, contentStart);
            if (closeIdx < 0) {
                throw new HandlebarsException("Unclosed mustache tag at index " + openIdx);
            }

            String inner = template.substring(contentStart, closeIdx).trim();
            pos = closeIdx + closeDelim.length();

            if (inner.isEmpty()) {
                throw new HandlebarsException("Empty mustache tag at index " + openIdx);
            }

            // Short comment {{! ... }}
            if (!raw && inner.startsWith("!")) {
                continue;
            }

            if (!raw && inner.startsWith("#")) {
                ParsedInvocation inv = parseInvocation(inner.substring(1).trim(), openIdx);
                blockStack.push(new OpenBlock(inv.name(), inv.args(), inv.hash(), new ArrayList<>(), new ArrayList<>(), false));
            } else if (!raw && inner.equals("else")) {
                if (blockStack.isEmpty()) {
                    throw new HandlebarsException("Unexpected {{else}} outside of a block at index " + openIdx);
                }
                OpenBlock top = blockStack.pop();
                if (top.inElse()) {
                    throw new HandlebarsException("Duplicate {{else}} inside block #" + top.name());
                }
                blockStack.push(top.switchToElse());
            } else if (!raw && inner.startsWith("/")) {
                String closingName = inner.substring(1).trim();
                if (blockStack.isEmpty()) {
                    throw new HandlebarsException("Unexpected closing tag {{/" + closingName + "}} at index " + openIdx);
                }
                OpenBlock top = blockStack.pop();
                if (!top.name().equals(closingName)) {
                    throw new HandlebarsException("Mismatched closing tag: expected {{/" + top.name() + "}} but found {{/" + closingName + "}}");
                }
                BlockNode completed = new BlockNode(top.name(), top.args(), top.hash(), List.copyOf(top.body()), List.copyOf(top.inverse()));
                currentList(root, blockStack).add(completed);
            } else {
                ParsedInvocation inv = parseInvocation(inner, openIdx);
                currentList(root, blockStack).add(new ExprNode(inv.name(), inv.args(), inv.hash(), raw));
            }
        }

        if (!blockStack.isEmpty()) {
            throw new HandlebarsException("Unclosed block helper: #" + blockStack.peek().name());
        }
        return root;
    }

    private static List<Node> currentList(List<Node> root, Deque<OpenBlock> stack) {
        return stack.isEmpty() ? root : stack.peek().currentTarget();
    }

    private record ParsedInvocation(String name, List<ArgToken> args, Map<String, ArgToken> hash) {
    }

    private static ParsedInvocation parseInvocation(String expr, int offset) {
        List<String> tokens = tokenize(expr, offset);
        if (tokens.isEmpty()) {
            throw new HandlebarsException("Empty expression at index " + offset);
        }
        String name = tokens.get(0);
        List<ArgToken> args = new ArrayList<>();
        Map<String, ArgToken> hash = new LinkedHashMap<>();

        for (int i = 1; i < tokens.size(); i++) {
            String tok = tokens.get(i);
            int eqIdx = findHashEquals(tok);
            if (eqIdx > 0) {
                String key = tok.substring(0, eqIdx);
                String valStr = tok.substring(eqIdx + 1);
                hash.put(key, parseArgToken(valStr));
            } else {
                args.add(parseArgToken(tok));
            }
        }
        return new ParsedInvocation(name, List.copyOf(args), Collections.unmodifiableMap(hash));
    }

    private static int findHashEquals(String token) {
        if (token.startsWith("\"") || token.startsWith("'")) {
            return -1;
        }
        return token.indexOf('=');
    }

    private static ArgToken parseArgToken(String token) {
        if ((token.startsWith("\"") && token.endsWith("\"") && token.length() >= 2)
                || (token.startsWith("'") && token.endsWith("'") && token.length() >= 2)) {
            return new LiteralArg(unescapeString(token.substring(1, token.length() - 1)));
        }
        if (token.equals("true")) {
            return new LiteralArg(Boolean.TRUE);
        }
        if (token.equals("false")) {
            return new LiteralArg(Boolean.FALSE);
        }
        if (token.equals("null")) {
            return new LiteralArg(null);
        }
        if (isNumeric(token)) {
            if (token.contains(".")) {
                return new LiteralArg(Double.parseDouble(token));
            }
            return new LiteralArg(Long.parseLong(token));
        }
        return new PathArg(token);
    }

    private static boolean isNumeric(String s) {
        if (s.isEmpty()) {
            return false;
        }
        int start = (s.charAt(0) == '-') ? 1 : 0;
        if (start == s.length()) {
            return false;
        }
        boolean dotSeen = false;
        for (int i = start; i < s.length(); i++) {
            char c = s.charAt(i);
            if (c == '.') {
                if (dotSeen) {
                    return false;
                }
                dotSeen = true;
            } else if (!Character.isDigit(c)) {
                return false;
            }
        }
        return true;
    }

    private static String unescapeString(String raw) {
        StringBuilder sb = new StringBuilder(raw.length());
        for (int i = 0; i < raw.length(); i++) {
            char c = raw.charAt(i);
            if (c == '\\' && i + 1 < raw.length()) {
                char next = raw.charAt(++i);
                switch (next) {
                    case 'n' -> sb.append('\n');
                    case 't' -> sb.append('\t');
                    case 'r' -> sb.append('\r');
                    default -> sb.append(next);
                }
            } else {
                sb.append(c);
            }
        }
        return sb.toString();
    }

    private static List<String> tokenize(String expr, int offset) {
        List<String> tokens = new ArrayList<>();
        StringBuilder current = new StringBuilder();
        char quote = 0;
        int i = 0;
        int len = expr.length();

        while (i < len) {
            char c = expr.charAt(i);
            if (quote != 0) {
                current.append(c);
                if (c == '\\' && i + 1 < len) {
                    current.append(expr.charAt(++i));
                } else if (c == quote) {
                    quote = 0;
                }
            } else if (c == '"' || c == '\'') {
                quote = c;
                current.append(c);
            } else if (Character.isWhitespace(c)) {
                if (!current.isEmpty()) {
                    tokens.add(current.toString());
                    current.setLength(0);
                }
            } else {
                current.append(c);
            }
            i++;
        }
        if (quote != 0) {
            throw new HandlebarsException("Unterminated string literal in expression at index " + offset);
        }
        if (!current.isEmpty()) {
            tokens.add(current.toString());
        }
        return tokens;
    }
}
