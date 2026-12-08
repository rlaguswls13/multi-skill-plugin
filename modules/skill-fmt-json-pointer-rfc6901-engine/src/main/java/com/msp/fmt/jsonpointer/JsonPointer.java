package com.msp.fmt.jsonpointer;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;

/**
 * Pure Java 21 RFC 6901 JSON Pointer engine supporting lookup, immutable set, and immutable remove
 * over nested {@code Map<String, Object>} and {@code List<Object>} structures.
 * <p>
 * Escape rules strictly follow RFC 6901 Section 4: {@code ~1} is unescaped to {@code /} before
 * {@code ~0} is unescaped to {@code ~}, so {@code ~01} evaluates to {@code ~1}.
 */
public final class JsonPointer {

    private static final JsonPointer ROOT = new JsonPointer(List.of());

    private final List<String> tokens;

    private JsonPointer(List<String> tokens) {
        this.tokens = List.copyOf(tokens);
    }

    public static JsonPointer root() {
        return ROOT;
    }

    /**
     * Compiles an RFC 6901 pointer string (e.g., {@code ""}, {@code "/a/0/b~1c"}).
     */
    public static JsonPointer compile(String pointer) {
        Objects.requireNonNull(pointer, "pointer must not be null");
        if (pointer.isEmpty()) {
            return ROOT;
        }
        if (pointer.charAt(0) != '/') {
            throw new JsonPointerException("Non-empty JSON Pointer must start with '/': " + pointer);
        }
        String[] rawSegments = pointer.substring(1).split("/", -1);
        List<String> decoded = new ArrayList<>(rawSegments.length);
        for (String segment : rawSegments) {
            decoded.add(unescapeToken(segment));
        }
        return new JsonPointer(decoded);
    }

    /**
     * Builds a pointer from already-unescaped reference tokens.
     */
    public static JsonPointer of(String... rawTokens) {
        Objects.requireNonNull(rawTokens, "rawTokens must not be null");
        if (rawTokens.length == 0) {
            return ROOT;
        }
        List<String> list = new ArrayList<>(rawTokens.length);
        for (String token : rawTokens) {
            list.add(Objects.requireNonNull(token, "token must not be null"));
        }
        return new JsonPointer(list);
    }

    public List<String> tokens() {
        return tokens;
    }

    public boolean isRoot() {
        return tokens.isEmpty();
    }

    public String toPointerString() {
        if (tokens.isEmpty()) {
            return "";
        }
        StringBuilder sb = new StringBuilder();
        for (String token : tokens) {
            sb.append('/').append(escapeToken(token));
        }
        return sb.toString();
    }

    /**
     * Evaluates this pointer against {@code document}, returning {@link Optional#empty()} if the
     * path does not exist or points to {@code null}.
     */
    public Optional<Object> evaluate(Object document) {
        if (!exists(document)) {
            return Optional.empty();
        }
        return Optional.ofNullable(getOrThrow(document));
    }

    /**
     * Returns {@code true} if the referenced location exists in {@code document} (even if its value is {@code null}).
     */
    public boolean exists(Object document) {
        Object current = document;
        for (String token : tokens) {
            if (current instanceof Map<?, ?> map) {
                if (!map.containsKey(token)) {
                    return false;
                }
                current = map.get(token);
            } else if (current instanceof List<?> list) {
                int idx = parseArrayIndexOrNegative(token);
                if (idx < 0 || idx >= list.size()) {
                    return false;
                }
                current = list.get(idx);
            } else {
                return false;
            }
        }
        return true;
    }

    /**
     * Evaluates this pointer and returns the target value (which may be {@code null}), or throws
     * {@link JsonPointerException} if any segment along the path cannot be resolved.
     */
    public Object getOrThrow(Object document) {
        Object current = document;
        for (int i = 0; i < tokens.size(); i++) {
            String token = tokens.get(i);
            if (current instanceof Map<?, ?> map) {
                if (!map.containsKey(token)) {
                    throw new JsonPointerException("Missing object key '" + token + "' at segment " + i);
                }
                current = map.get(token);
            } else if (current instanceof List<?> list) {
                int idx = parseArrayIndexStrict(token);
                if (idx >= list.size()) {
                    throw new JsonPointerException("Array index " + idx + " out of bounds (size " + list.size() + ")");
                }
                current = list.get(idx);
            } else {
                throw new JsonPointerException("Cannot traverse into non-container at segment '" + token + "'");
            }
        }
        return current;
    }

    /**
     * Immutably sets or replaces the value at this pointer, returning a new root document.
     * Supports {@code "-"} on a {@link List} to append to the end of the array.
     */
    public Object set(Object document, Object newValue) {
        if (tokens.isEmpty()) {
            return deepCopy(newValue);
        }
        return setRecursive(document, 0, deepCopy(newValue));
    }

    /**
     * Immutably removes the member or array element at this pointer, returning a new root document.
     */
    public Object remove(Object document) {
        if (tokens.isEmpty()) {
            throw new JsonPointerException("Cannot remove root document");
        }
        return removeRecursive(document, 0);
    }

    public static Optional<Object> evaluate(Object document, String pointer) {
        return compile(pointer).evaluate(document);
    }

    public static Object set(Object document, String pointer, Object newValue) {
        return compile(pointer).set(document, newValue);
    }

    public static Object remove(Object document, String pointer) {
        return compile(pointer).remove(document);
    }

    private Object setRecursive(Object current, int depth, Object newValue) {
        String token = tokens.get(depth);
        boolean isLeaf = (depth == tokens.size() - 1);

        if (current instanceof Map<?, ?> map) {
            Map<String, Object> copy = copyMap(map);
            if (isLeaf) {
                copy.put(token, newValue);
            } else {
                if (!copy.containsKey(token)) {
                    throw new JsonPointerException("Intermediate object key '" + token + "' does not exist");
                }
                copy.put(token, setRecursive(copy.get(token), depth + 1, newValue));
            }
            return copy;
        }
        if (current instanceof List<?> list) {
            List<Object> copy = copyList(list);
            if (isLeaf && "-".equals(token)) {
                copy.add(newValue);
                return copy;
            }
            int idx = parseArrayIndexStrict(token);
            if (idx >= copy.size()) {
                throw new JsonPointerException("Array index " + idx + " out of bounds (size " + copy.size() + ")");
            }
            if (isLeaf) {
                copy.set(idx, newValue);
            } else {
                copy.set(idx, setRecursive(copy.get(idx), depth + 1, newValue));
            }
            return copy;
        }
        throw new JsonPointerException("Cannot set token '" + token + "' on non-container value");
    }

    private Object removeRecursive(Object current, int depth) {
        String token = tokens.get(depth);
        boolean isLeaf = (depth == tokens.size() - 1);

        if (current instanceof Map<?, ?> map) {
            Map<String, Object> copy = copyMap(map);
            if (!copy.containsKey(token)) {
                throw new JsonPointerException("Object key '" + token + "' does not exist");
            }
            if (isLeaf) {
                copy.remove(token);
            } else {
                copy.put(token, removeRecursive(copy.get(token), depth + 1));
            }
            return copy;
        }
        if (current instanceof List<?> list) {
            List<Object> copy = copyList(list);
            int idx = parseArrayIndexStrict(token);
            if (idx >= copy.size()) {
                throw new JsonPointerException("Array index " + idx + " out of bounds (size " + copy.size() + ")");
            }
            if (isLeaf) {
                copy.remove(idx);
            } else {
                copy.set(idx, removeRecursive(copy.get(idx), depth + 1));
            }
            return copy;
        }
        throw new JsonPointerException("Cannot remove token '" + token + "' from non-container value");
    }

    private static String unescapeToken(String segment) {
        StringBuilder sb = new StringBuilder(segment.length());
        for (int i = 0; i < segment.length(); i++) {
            char c = segment.charAt(i);
            if (c == '~') {
                if (i + 1 >= segment.length()) {
                    throw new JsonPointerException("Invalid trailing '~' escape in token: " + segment);
                }
                char next = segment.charAt(++i);
                if (next == '0') {
                    sb.append('~');
                } else if (next == '1') {
                    sb.append('/');
                } else {
                    throw new JsonPointerException("Invalid escape sequence '~" + next + "' in token: " + segment);
                }
            } else {
                sb.append(c);
            }
        }
        return sb.toString();
    }

    private static String escapeToken(String token) {
        StringBuilder sb = new StringBuilder(token.length());
        for (int i = 0; i < token.length(); i++) {
            char c = token.charAt(i);
            if (c == '~') {
                sb.append("~0");
            } else if (c == '/') {
                sb.append("~1");
            } else {
                sb.append(c);
            }
        }
        return sb.toString();
    }

    private static int parseArrayIndexOrNegative(String token) {
        if ("0".equals(token)) {
            return 0;
        }
        if (token.isEmpty() || token.charAt(0) < '1' || token.charAt(0) > '9') {
            return -1;
        }
        for (int i = 1; i < token.length(); i++) {
            char c = token.charAt(i);
            if (c < '0' || c > '9') {
                return -1;
            }
        }
        try {
            return Integer.parseInt(token);
        } catch (NumberFormatException e) {
            return -1;
        }
    }

    private static int parseArrayIndexStrict(String token) {
        int idx = parseArrayIndexOrNegative(token);
        if (idx < 0) {
            throw new JsonPointerException("Invalid RFC 6901 array index: '" + token + "'");
        }
        return idx;
    }

    private static Map<String, Object> copyMap(Map<?, ?> map) {
        Map<String, Object> copy = new LinkedHashMap<>();
        for (Map.Entry<?, ?> entry : map.entrySet()) {
            copy.put(String.valueOf(entry.getKey()), deepCopy(entry.getValue()));
        }
        return copy;
    }

    private static List<Object> copyList(List<?> list) {
        List<Object> copy = new ArrayList<>(list.size());
        for (Object item : list) {
            copy.add(deepCopy(item));
        }
        return copy;
    }

    private static Object deepCopy(Object value) {
        if (value instanceof Map<?, ?> map) {
            return copyMap(map);
        }
        if (value instanceof List<?> list) {
            return copyList(list);
        }
        return value;
    }

    @Override
    public String toString() {
        return toPointerString();
    }

    @Override
    public boolean equals(Object obj) {
        return (obj instanceof JsonPointer other) && tokens.equals(other.tokens);
    }

    @Override
    public int hashCode() {
        return tokens.hashCode();
    }
}
