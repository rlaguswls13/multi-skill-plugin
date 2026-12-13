package com.msp.dsl.jinja;

import com.msp.dsl.jinja.JinjaTemplate.ForNode;
import com.msp.dsl.jinja.JinjaTemplate.IfBranch;
import com.msp.dsl.jinja.JinjaTemplate.IfNode;
import com.msp.dsl.jinja.JinjaTemplate.Node;
import com.msp.dsl.jinja.JinjaTemplate.OutputNode;
import com.msp.dsl.jinja.JinjaTemplate.SetNode;
import com.msp.dsl.jinja.JinjaTemplate.TextNode;

import java.lang.reflect.Array;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Pure Java 21 Jinja-style template engine supporting {@code {{ expr | filter }}},
 * {@code {% if %}/{% elif %}/{% else %}/{% endif %}}, {@code {% for x in items %}},
 * {@code {% set x = expr %}}, comments {@code {# ... #}}, comparisons, boolean logic,
 * and custom filter registration.
 */
public final class JinjaEngine {

    private static final Pattern SET_PATTERN = Pattern.compile("^set\\s+([A-Za-z_][A-Za-z0-9_]*)\\s*=\\s*(.+)$", Pattern.DOTALL);
    private static final Pattern FOR_PATTERN = Pattern.compile("^for\\s+([A-Za-z_][A-Za-z0-9_]*)\\s+in\\s+(.+)$", Pattern.DOTALL);

    private final Map<String, JinjaFilter> filters = new LinkedHashMap<>();

    public JinjaEngine() {
        registerBuiltInFilters();
    }

    /**
     * Registers or overrides a named pipe filter.
     */
    public JinjaEngine registerFilter(String name, JinjaFilter filter) {
        Objects.requireNonNull(name, "filter name must not be null");
        Objects.requireNonNull(filter, "filter must not be null");
        if (name.isBlank()) {
            throw new JinjaException("Filter name must not be blank");
        }
        filters.put(name, filter);
        return this;
    }

    /**
     * Compiles a Jinja template string into a reusable {@link JinjaTemplate}.
     */
    public JinjaTemplate compile(String template) {
        if (template == null) {
            throw new JinjaException("Template must not be null");
        }
        List<RawSegment> segments = lexTemplate(template);
        Cursor cursor = new Cursor(segments);
        List<Node> root = parseBlock(cursor, List.of());
        if (cursor.hasNext()) {
            throw new JinjaException("Unexpected tag: " + cursor.peek().content());
        }
        return new JinjaTemplate(root, filters);
    }

    /**
     * Compiles and immediately renders a Jinja template.
     */
    public String render(String template, Map<String, ?> context) {
        return compile(template).render(context);
    }

    /**
     * Static convenience helper using default built-in filters.
     */
    public static String renderDefault(String template, Map<String, ?> context) {
        return new JinjaEngine().render(template, context);
    }

    private enum SegType { TEXT, OUTPUT, TAG }

    private record RawSegment(SegType type, String content) {
    }

    private static final class Cursor {
        final List<RawSegment> segments;
        int pos = 0;

        Cursor(List<RawSegment> segments) {
            this.segments = segments;
        }

        boolean hasNext() {
            return pos < segments.size();
        }

        RawSegment peek() {
            return segments.get(pos);
        }

        RawSegment next() {
            return segments.get(pos++);
        }
    }

    private static List<RawSegment> lexTemplate(String template) {
        List<RawSegment> out = new ArrayList<>();
        int pos = 0;
        int len = template.length();
        while (pos < len) {
            int nextOpen = findNextDelimiter(template, pos);
            if (nextOpen < 0) {
                out.add(new RawSegment(SegType.TEXT, template.substring(pos)));
                break;
            }
            if (nextOpen > pos) {
                out.add(new RawSegment(SegType.TEXT, template.substring(pos, nextOpen)));
            }
            char kind = template.charAt(nextOpen + 1);
            String close = switch (kind) {
                case '{' -> "}}";
                case '%' -> "%}";
                case '#' -> "#}";
                default -> throw new JinjaException("Invalid delimiter at index " + nextOpen);
            };
            int closeIdx = template.indexOf(close, nextOpen + 2);
            if (closeIdx < 0) {
                throw new JinjaException("Unclosed template tag starting at index " + nextOpen);
            }
            String inner = template.substring(nextOpen + 2, closeIdx).trim();
            pos = closeIdx + 2;
            if (kind == '#') {
                continue; // comment
            }
            if (inner.isEmpty()) {
                throw new JinjaException("Empty template tag at index " + nextOpen);
            }
            out.add(new RawSegment(kind == '{' ? SegType.OUTPUT : SegType.TAG, inner));
        }
        return out;
    }

    private static int findNextDelimiter(String s, int from) {
        int len = s.length();
        for (int i = from; i < len - 1; i++) {
            if (s.charAt(i) == '{') {
                char next = s.charAt(i + 1);
                if (next == '{' || next == '%' || next == '#') {
                    return i;
                }
            }
        }
        return -1;
    }

    private static List<Node> parseBlock(Cursor cursor, List<String> stopKeywords) {
        List<Node> nodes = new ArrayList<>();
        while (cursor.hasNext()) {
            RawSegment seg = cursor.peek();
            if (seg.type() == SegType.TEXT) {
                cursor.next();
                nodes.add(new TextNode(seg.content()));
            } else if (seg.type() == SegType.OUTPUT) {
                cursor.next();
                nodes.add(new OutputNode(seg.content()));
            } else {
                String tag = seg.content();
                String kw = firstWord(tag);
                if (stopKeywords.contains(kw)) {
                    return nodes;
                }
                cursor.next();
                switch (kw) {
                    case "if" -> nodes.add(parseIf(tag, cursor));
                    case "for" -> nodes.add(parseFor(tag, cursor));
                    case "set" -> nodes.add(parseSet(tag));
                    default -> throw new JinjaException("Unexpected or unsupported Jinja tag: {% " + tag + " %}");
                }
            }
        }
        if (!stopKeywords.isEmpty()) {
            throw new JinjaException("Unclosed Jinja block; expected one of " + stopKeywords);
        }
        return nodes;
    }

    private static IfNode parseIf(String openTag, Cursor cursor) {
        String cond = openTag.substring(2).trim();
        if (cond.isEmpty()) {
            throw new JinjaException("Missing condition in {% if %}");
        }
        List<IfBranch> branches = new ArrayList<>();
        List<Node> firstBody = parseBlock(cursor, List.of("elif", "else", "endif"));
        branches.add(new IfBranch(cond, firstBody));

        List<Node> elseBody = List.of();
        while (cursor.hasNext()) {
            RawSegment seg = cursor.next();
            String kw = firstWord(seg.content());
            if (kw.equals("elif")) {
                String elifCond = seg.content().substring(4).trim();
                if (elifCond.isEmpty()) {
                    throw new JinjaException("Missing condition in {% elif %}");
                }
                List<Node> body = parseBlock(cursor, List.of("elif", "else", "endif"));
                branches.add(new IfBranch(elifCond, body));
            } else if (kw.equals("else")) {
                elseBody = parseBlock(cursor, List.of("endif"));
            } else if (kw.equals("endif")) {
                return new IfNode(List.copyOf(branches), List.copyOf(elseBody));
            } else {
                throw new JinjaException("Unexpected tag inside {% if %}: " + seg.content());
            }
        }
        throw new JinjaException("Unclosed {% if %} block; missing {% endif %}");
    }

    private static ForNode parseFor(String openTag, Cursor cursor) {
        Matcher m = FOR_PATTERN.matcher(openTag);
        if (!m.matches()) {
            throw new JinjaException("Invalid {% for %} syntax: " + openTag);
        }
        String varName = m.group(1);
        String iterableExpr = m.group(2).trim();
        List<Node> body = parseBlock(cursor, List.of("else", "endfor"));
        List<Node> elseBody = List.of();

        if (!cursor.hasNext()) {
            throw new JinjaException("Unclosed {% for %} block; missing {% endfor %}");
        }
        RawSegment next = cursor.next();
        String kw = firstWord(next.content());
        if (kw.equals("else")) {
            elseBody = parseBlock(cursor, List.of("endfor"));
            if (!cursor.hasNext() || !firstWord(cursor.next().content()).equals("endfor")) {
                throw new JinjaException("Unclosed {% for %} block after {% else %}; missing {% endfor %}");
            }
        } else if (!kw.equals("endfor")) {
            throw new JinjaException("Expected {% endfor %} but found: " + next.content());
        }
        return new ForNode(varName, iterableExpr, List.copyOf(body), List.copyOf(elseBody));
    }

    private static SetNode parseSet(String tag) {
        Matcher m = SET_PATTERN.matcher(tag);
        if (!m.matches()) {
            throw new JinjaException("Invalid {% set %} syntax: " + tag);
        }
        return new SetNode(m.group(1), m.group(2).trim());
    }

    private static String firstWord(String tag) {
        int i = 0;
        while (i < tag.length() && !Character.isWhitespace(tag.charAt(i))) {
            i++;
        }
        return tag.substring(0, i);
    }

    private void registerBuiltInFilters() {
        filters.put("upper", (v, args) -> v == null ? "" : v.toString().toUpperCase(Locale.ROOT));
        filters.put("lower", (v, args) -> v == null ? "" : v.toString().toLowerCase(Locale.ROOT));
        filters.put("trim", (v, args) -> v == null ? "" : v.toString().trim());
        filters.put("capitalize", (v, args) -> {
            if (v == null) return "";
            String s = v.toString();
            if (s.isEmpty()) return "";
            return Character.toUpperCase(s.charAt(0)) + s.substring(1).toLowerCase(Locale.ROOT);
        });
        filters.put("title", (v, args) -> {
            if (v == null) return "";
            String[] words = v.toString().split("\\s+");
            StringBuilder sb = new StringBuilder();
            for (int i = 0; i < words.length; i++) {
                if (i > 0) sb.append(' ');
                String w = words[i];
                if (!w.isEmpty()) {
                    sb.append(Character.toUpperCase(w.charAt(0))).append(w.substring(1).toLowerCase(Locale.ROOT));
                }
            }
            return sb.toString();
        });
        filters.put("default", (v, args) -> {
            Object fallback = args.isEmpty() ? "" : args.get(0);
            if (v == null || (v instanceof String s && s.isEmpty())) {
                return fallback;
            }
            return v;
        });
        filters.put("join", (v, args) -> {
            String sep = args.isEmpty() ? "" : String.valueOf(args.get(0));
            if (v == null) return "";
            if (v instanceof Iterable<?> it) {
                StringBuilder sb = new StringBuilder();
                boolean first = true;
                for (Object item : it) {
                    if (!first) sb.append(sep);
                    sb.append(item == null ? "" : item.toString());
                    first = false;
                }
                return sb.toString();
            }
            return v.toString();
        });
        filters.put("length", (v, args) -> {
            if (v == null) return 0;
            if (v instanceof CharSequence cs) return cs.length();
            if (v instanceof Collection<?> c) return c.size();
            if (v instanceof Map<?, ?> m) return m.size();
            if (v.getClass().isArray()) return Array.getLength(v);
            return 0;
        });
        filters.put("replace", (v, args) -> {
            if (v == null) return "";
            if (args.size() < 2) throw new JinjaException("replace filter requires 2 arguments (old, new)");
            return v.toString().replace(String.valueOf(args.get(0)), String.valueOf(args.get(1)));
        });
        filters.put("escape", (v, args) -> v == null ? "" : escapeHtml(v.toString()));
        filters.put("first", (v, args) -> {
            if (v instanceof List<?> list && !list.isEmpty()) return list.get(0);
            if (v instanceof String s && !s.isEmpty()) return String.valueOf(s.charAt(0));
            return null;
        });
        filters.put("last", (v, args) -> {
            if (v instanceof List<?> list && !list.isEmpty()) return list.get(list.size() - 1);
            if (v instanceof String s && !s.isEmpty()) return String.valueOf(s.charAt(s.length() - 1));
            return null;
        });
        filters.put("reverse", (v, args) -> {
            if (v instanceof List<?> list) {
                List<Object> copy = new ArrayList<>(list);
                Collections.reverse(copy);
                return copy;
            }
            if (v instanceof String s) {
                return new StringBuilder(s).reverse().toString();
            }
            return v;
        });
        filters.put("sort", (v, args) -> {
            if (v instanceof Collection<?> c) {
                List<Object> copy = new ArrayList<>(c);
                copy.sort(Comparator.comparing(String::valueOf));
                return copy;
            }
            return v;
        });
        filters.put("abs", (v, args) -> v instanceof Number n ? Math.abs(n.doubleValue()) : v);
        filters.put("round", (v, args) -> v instanceof Number n ? Math.round(n.doubleValue()) : v);
        filters.put("int", (v, args) -> {
            if (v instanceof Number n) return n.longValue();
            if (v instanceof String s) return Long.parseLong(s.trim());
            return 0L;
        });
        filters.put("string", (v, args) -> v == null ? "" : v.toString());
    }

    private static String escapeHtml(String s) {
        StringBuilder sb = new StringBuilder(s.length() + 16);
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            switch (c) {
                case '&' -> sb.append("&amp;");
                case '<' -> sb.append("&lt;");
                case '>' -> sb.append("&gt;");
                case '"' -> sb.append("&quot;");
                case '\'' -> sb.append("&#39;");
                default -> sb.append(c);
            }
        }
        return sb.toString();
    }
}
