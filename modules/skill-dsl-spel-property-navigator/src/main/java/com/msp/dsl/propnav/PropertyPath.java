package com.msp.dsl.propnav;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Compiled, immutable property navigation path (e.g. {@code a.b[0].c?.d}).
 */
public final class PropertyPath {

    public sealed interface Step permits PropertyStep, IndexStep, MapKeyStep {
        boolean nullSafe();
    }

    public record PropertyStep(String name, boolean nullSafe) implements Step {}
    public record IndexStep(int index, boolean nullSafe) implements Step {}
    public record MapKeyStep(String key, boolean nullSafe) implements Step {}

    private final String rawPath;
    private final List<Step> steps;

    private PropertyPath(String rawPath, List<Step> steps) {
        this.rawPath = rawPath;
        this.steps = Collections.unmodifiableList(steps);
    }

    public String rawPath() {
        return rawPath;
    }

    public List<Step> steps() {
        return steps;
    }

    public static PropertyPath parse(String path) {
        if (path == null || path.isBlank()) {
            throw new PropertyNavigationException("Property path must not be null or blank");
        }
        String src = path.trim();
        int n = src.length();
        int i = 0;
        List<Step> steps = new ArrayList<>();

        while (i < n) {
            boolean nullSafe = false;
            char c = src.charAt(i);

            if (c == '?') {
                nullSafe = true;
                i++;
                if (i >= n) {
                    throw new PropertyNavigationException("Dangling '?' at end of path: " + path);
                }
                c = src.charAt(i);
                if (c == '.') {
                    i++;
                    if (i >= n) {
                        throw new PropertyNavigationException("Dangling '?.' at end of path: " + path);
                    }
                    c = src.charAt(i);
                } else if (c != '[') {
                    throw new PropertyNavigationException("Expected '.' or '[' after '?' at index " + i);
                }
            } else if (c == '.') {
                if (steps.isEmpty()) {
                    throw new PropertyNavigationException("Path must not start with '.'");
                }
                i++;
                if (i >= n) {
                    throw new PropertyNavigationException("Dangling '.' at end of path: " + path);
                }
                c = src.charAt(i);
            }

            if (c == '[') {
                i++;
                if (i >= n) {
                    throw new PropertyNavigationException("Unclosed '[' in path: " + path);
                }
                char next = src.charAt(i);
                if (next == '\'' || next == '"') {
                    char quote = next;
                    i++;
                    StringBuilder sb = new StringBuilder();
                    boolean closed = false;
                    while (i < n) {
                        char ch = src.charAt(i++);
                        if (ch == '\\' && i < n) {
                            sb.append(src.charAt(i++));
                        } else if (ch == quote) {
                            closed = true;
                            break;
                        } else {
                            sb.append(ch);
                        }
                    }
                    if (!closed || i >= n || src.charAt(i) != ']') {
                        throw new PropertyNavigationException("Expected closing quote and ']' in path: " + path);
                    }
                    i++; // consume ']'
                    steps.add(new MapKeyStep(sb.toString(), nullSafe));
                } else {
                    int start = i;
                    if (src.charAt(i) == '-') {
                        i++;
                    }
                    while (i < n && Character.isDigit(src.charAt(i))) {
                        i++;
                    }
                    if (i >= n || src.charAt(i) != ']' || start == i) {
                        throw new PropertyNavigationException("Invalid array/list index in path: " + path);
                    }
                    int idx;
                    try {
                        idx = Integer.parseInt(src.substring(start, i));
                    } catch (NumberFormatException e) {
                        throw new PropertyNavigationException("Invalid integer index in path: " + path, e);
                    }
                    i++; // consume ']'
                    steps.add(new IndexStep(idx, nullSafe));
                }
            } else if (Character.isJavaIdentifierStart(c)) {
                int start = i;
                while (i < n && Character.isJavaIdentifierPart(src.charAt(i))) {
                    i++;
                }
                String ident = src.substring(start, i);
                steps.add(new PropertyStep(ident, nullSafe));
            } else {
                throw new PropertyNavigationException("Unexpected character '" + c + "' at index " + i + " in path: " + path);
            }
        }

        if (steps.isEmpty()) {
            throw new PropertyNavigationException("Property path contains no navigation steps: " + path);
        }
        return new PropertyPath(src, steps);
    }
}
