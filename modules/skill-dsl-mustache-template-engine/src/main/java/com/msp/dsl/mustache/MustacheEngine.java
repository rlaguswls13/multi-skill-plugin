package com.msp.dsl.mustache;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import java.util.Map;

/**
 * Pure Java 21 Mustache template compiler and renderer.
 *
 * <p>Supports:
 * <ul>
 *   <li>{@code {{var}}} — HTML-escaped variable interpolation</li>
 *   <li>{@code {{{var}}}} and {@code {{& var}}} — unescaped variable interpolation</li>
 *   <li>Dotted paths such as {@code {{user.profile.name}}} and implicit iterator {@code {{.}}}</li>
 *   <li>Sections {@code {{#items}}...{{/items}}} and inverted sections {@code {{^items}}...{{/items}}}</li>
 *   <li>Comments {@code {{! ignored }}}</li>
 * </ul>
 */
public final class MustacheEngine {

    private MustacheEngine() {
    }

    /**
     * Compiles a Mustache template string into a reusable, thread-safe {@link MustacheTemplate}.
     */
    public static MustacheTemplate compile(String template) {
        if (template == null) {
            throw new MustacheException("Template must not be null");
        }

        Deque<SectionFrame> frames = new ArrayDeque<>();
        frames.push(new SectionFrame(null, false, new ArrayList<>()));

        int pos = 0;
        int len = template.length();

        while (pos < len) {
            int openIdx = template.indexOf("{{", pos);
            if (openIdx < 0) {
                addText(frames.peek().nodes, template.substring(pos));
                break;
            }
            if (openIdx > pos) {
                addText(frames.peek().nodes, template.substring(pos, openIdx));
            }

            // Triple mustache {{{var}}}
            if (openIdx + 2 < len && template.charAt(openIdx + 2) == '{') {
                int closeIdx = template.indexOf("}}}", openIdx + 3);
                if (closeIdx < 0) {
                    throw new MustacheException("Unclosed triple mustache tag at position " + openIdx);
                }
                String key = template.substring(openIdx + 3, closeIdx).trim();
                if (key.isEmpty()) {
                    throw new MustacheException("Empty triple mustache tag at position " + openIdx);
                }
                frames.peek().nodes.add(new MustacheTemplate.VariableNode(key, false));
                pos = closeIdx + 3;
                continue;
            }

            int closeIdx = template.indexOf("}}", openIdx + 2);
            if (closeIdx < 0) {
                throw new MustacheException("Unclosed mustache tag at position " + openIdx);
            }

            String rawTag = template.substring(openIdx + 2, closeIdx).trim();
            pos = closeIdx + 2;

            if (rawTag.isEmpty()) {
                throw new MustacheException("Empty mustache tag at position " + openIdx);
            }

            char sigil = rawTag.charAt(0);
            switch (sigil) {
                case '!' -> {
                    // Comment — ignore
                }
                case '&' -> {
                    String key = rawTag.substring(1).trim();
                    if (key.isEmpty()) {
                        throw new MustacheException("Empty unescaped tag at position " + openIdx);
                    }
                    frames.peek().nodes.add(new MustacheTemplate.VariableNode(key, false));
                }
                case '#', '^' -> {
                    String key = rawTag.substring(1).trim();
                    if (key.isEmpty()) {
                        throw new MustacheException("Empty section tag at position " + openIdx);
                    }
                    frames.push(new SectionFrame(key, sigil == '^', new ArrayList<>()));
                }
                case '/' -> {
                    String key = rawTag.substring(1).trim();
                    if (frames.size() <= 1) {
                        throw new MustacheException("Unexpected closing section '{{/" + key + "}}'");
                    }
                    SectionFrame closed = frames.pop();
                    if (!closed.key.equals(key)) {
                        throw new MustacheException(
                                "Mismatched closing section: expected '{{/" + closed.key + "}}' but found '{{/" + key + "}}'");
                    }
                    frames.peek().nodes.add(
                            new MustacheTemplate.SectionNode(closed.key, closed.inverted, closed.nodes));
                }
                default -> frames.peek().nodes.add(new MustacheTemplate.VariableNode(rawTag, true));
            }
        }

        if (frames.size() > 1) {
            throw new MustacheException("Unclosed section '{{#" + frames.peek().key + "}}'");
        }

        return new MustacheTemplate(frames.pop().nodes);
    }

    /**
     * Convenience method to compile and render a template in one step.
     */
    public static String render(String template, Map<String, ?> context) {
        return compile(template).render(context);
    }

    /**
     * Escapes HTML special characters ({@code &}, {@code <}, {@code >}, {@code "}, {@code '}).
     */
    public static String escapeHtml(String input) {
        if (input == null || input.isEmpty()) {
            return "";
        }
        StringBuilder sb = new StringBuilder(input.length() + 16);
        for (int i = 0; i < input.length(); i++) {
            char c = input.charAt(i);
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

    private static void addText(List<MustacheTemplate.Node> nodes, String text) {
        if (!text.isEmpty()) {
            nodes.add(new MustacheTemplate.TextNode(text));
        }
    }

    private record SectionFrame(String key, boolean inverted, List<MustacheTemplate.Node> nodes) {
    }
}
