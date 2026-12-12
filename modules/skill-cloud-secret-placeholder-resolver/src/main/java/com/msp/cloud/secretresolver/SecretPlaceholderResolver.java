package com.msp.cloud.secretresolver;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;

/**
 * Multi-source secret placeholder resolver supporting:
 * <ul>
 *   <li>{@code ${env:KEY}} and {@code ${env:KEY:-default}}</li>
 *   <li>{@code ${file:/path/to/secret}} and {@code ${file:/path/to/secret:-default}}</li>
 *   <li>{@code ${map:KEY}} and {@code ${map:KEY:-default}}</li>
 * </ul>
 *
 * <p>Supports chained/nested placeholders, explicit cycle detection, and
 * {@link ResolutionMode#STRICT} vs {@link ResolutionMode#LENIENT} missing-key handling.
 */
public final class SecretPlaceholderResolver {

    private static final int DEFAULT_MAX_DEPTH = 16;

    private final Map<String, String> envSource;
    private final Map<String, String> mapSource;
    private final Path baseDir;
    private final ResolutionMode mode;
    private final int maxDepth;
    private final boolean trimFileContent;

    private SecretPlaceholderResolver(Builder builder) {
        this.envSource = builder.envSource == null
                ? System.getenv()
                : Collections.unmodifiableMap(new LinkedHashMap<>(builder.envSource));
        this.mapSource = Collections.unmodifiableMap(new LinkedHashMap<>(builder.mapSource));
        this.baseDir = builder.baseDir;
        this.mode = builder.mode;
        this.maxDepth = builder.maxDepth;
        this.trimFileContent = builder.trimFileContent;
    }

    public static Builder builder() {
        return new Builder();
    }

    /**
     * Resolves all placeholders in {@code input}.
     */
    public String resolve(String input) {
        Objects.requireNonNull(input, "input must not be null");
        return resolveInternal(input, new LinkedHashSet<>(), 0);
    }

    /**
     * Resolves every value in {@code entries} and returns an immutable map preserving key order.
     */
    public Map<String, String> resolveAll(Map<String, String> entries) {
        Objects.requireNonNull(entries, "entries must not be null");
        Map<String, String> resolved = new LinkedHashMap<>(entries.size());
        for (Map.Entry<String, String> entry : entries.entrySet()) {
            String key = Objects.requireNonNull(entry.getKey(), "entry key must not be null");
            String val = entry.getValue();
            resolved.put(key, val == null ? null : resolve(val));
        }
        return Collections.unmodifiableMap(resolved);
    }

    private String resolveInternal(String text, Set<String> activeStack, int depth) {
        if (depth > maxDepth) {
            throw new SecretResolutionException(
                    "Maximum placeholder resolution depth (" + maxDepth + ") exceeded");
        }
        if (!text.contains("${")) {
            return text;
        }

        StringBuilder out = new StringBuilder(text.length());
        int idx = 0;
        while (idx < text.length()) {
            int start = text.indexOf("${", idx);
            if (start < 0) {
                out.append(text, idx, text.length());
                break;
            }
            out.append(text, idx, start);

            int end = findMatchingClosingBrace(text, start + 2);
            if (end < 0) {
                throw new SecretResolutionException("Unclosed placeholder starting at index " + start + ": " + text);
            }

            String expr = text.substring(start + 2, end);
            String fullToken = text.substring(start, end + 1);
            out.append(resolveExpression(expr, fullToken, activeStack, depth));
            idx = end + 1;
        }
        return out.toString();
    }

    private String resolveExpression(String expr, String fullToken, Set<String> activeStack, int depth) {
        if (expr.isBlank()) {
            throw new SecretResolutionException("Empty secret placeholder: " + fullToken);
        }

        int colonIdx = expr.indexOf(':');
        if (colonIdx <= 0) {
            throw new SecretResolutionException(
                    "Placeholder must specify scheme (env, file, map): " + fullToken);
        }

        String scheme = expr.substring(0, colonIdx).trim();
        String remainder = expr.substring(colonIdx + 1);

        int defaultSep = findTopLevelDefaultSeparator(remainder);
        String keyPart;
        String defaultPart = null;
        if (defaultSep >= 0) {
            keyPart = remainder.substring(0, defaultSep);
            defaultPart = remainder.substring(defaultSep + 2);
        } else {
            keyPart = remainder;
        }

        String resolvedKey = resolveInternal(keyPart, activeStack, depth + 1);
        if (resolvedKey.isBlank()) {
            throw new SecretResolutionException("Empty key in placeholder: " + fullToken);
        }

        String canonicalRef = scheme + ":" + resolvedKey;
        if (!activeStack.add(canonicalRef)) {
            throw new SecretResolutionException(
                    "Circular secret placeholder reference detected: " + activeStack + " -> " + canonicalRef);
        }

        try {
            Optional<String> rawValue = lookup(scheme, resolvedKey, fullToken);
            if (rawValue.isPresent()) {
                return resolveInternal(rawValue.get(), activeStack, depth + 1);
            }
            if (defaultPart != null) {
                return resolveInternal(defaultPart, activeStack, depth + 1);
            }
            if (mode == ResolutionMode.LENIENT) {
                return fullToken;
            }
            throw new SecretResolutionException("Unresolved secret placeholder: " + fullToken);
        } finally {
            activeStack.remove(canonicalRef);
        }
    }

    private Optional<String> lookup(String scheme, String key, String fullToken) {
        return switch (scheme) {
            case "env" -> Optional.ofNullable(envSource.get(key));
            case "map" -> Optional.ofNullable(mapSource.get(key));
            case "file" -> readSecretFile(key);
            default -> throw new SecretResolutionException(
                    "Unsupported secret placeholder scheme '" + scheme + "' in " + fullToken);
        };
    }

    private Optional<String> readSecretFile(String rawPath) {
        Path path = Path.of(rawPath);
        if (!path.isAbsolute() && baseDir != null) {
            path = baseDir.resolve(path);
        }
        if (!Files.exists(path) || !Files.isRegularFile(path)) {
            return Optional.empty();
        }
        try {
            String content = Files.readString(path, StandardCharsets.UTF_8);
            return Optional.of(trimFileContent ? content.trim() : content);
        } catch (IOException e) {
            throw new SecretResolutionException("Failed to read secret file: " + path, e);
        }
    }

    private static int findMatchingClosingBrace(String text, int fromIndex) {
        int nested = 0;
        for (int i = fromIndex; i < text.length(); i++) {
            char c = text.charAt(i);
            if (c == '$' && i + 1 < text.length() && text.charAt(i + 1) == '{') {
                nested++;
                i++;
            } else if (c == '}') {
                if (nested == 0) {
                    return i;
                }
                nested--;
            }
        }
        return -1;
    }

    private static int findTopLevelDefaultSeparator(String text) {
        int nested = 0;
        for (int i = 0; i < text.length() - 1; i++) {
            char c = text.charAt(i);
            if (c == '$' && text.charAt(i + 1) == '{') {
                nested++;
                i++;
            } else if (c == '}') {
                if (nested > 0) {
                    nested--;
                }
            } else if (nested == 0 && c == ':' && text.charAt(i + 1) == '-') {
                return i;
            }
        }
        return -1;
    }

    public static final class Builder {
        private Map<String, String> envSource;
        private final Map<String, String> mapSource = new LinkedHashMap<>();
        private Path baseDir;
        private ResolutionMode mode = ResolutionMode.STRICT;
        private int maxDepth = DEFAULT_MAX_DEPTH;
        private boolean trimFileContent = true;

        /** Overrides the environment variable source (defaults to {@link System#getenv()}). */
        public Builder env(Map<String, String> envSource) {
            Objects.requireNonNull(envSource, "envSource must not be null");
            this.envSource = envSource;
            return this;
        }

        /** Adds entries to the in-memory map source used by {@code ${map:KEY}}. */
        public Builder map(Map<String, String> mapSource) {
            Objects.requireNonNull(mapSource, "mapSource must not be null");
            this.mapSource.putAll(mapSource);
            return this;
        }

        /** Adds a single entry to the in-memory map source used by {@code ${map:KEY}}. */
        public Builder putMap(String key, String value) {
            Objects.requireNonNull(key, "key must not be null");
            Objects.requireNonNull(value, "value must not be null");
            this.mapSource.put(key, value);
            return this;
        }

        /** Sets an optional base directory for resolving relative {@code ${file:...}} paths. */
        public Builder baseDir(Path baseDir) {
            this.baseDir = baseDir;
            return this;
        }

        /** Sets {@link ResolutionMode#STRICT} (default) or {@link ResolutionMode#LENIENT}. */
        public Builder mode(ResolutionMode mode) {
            this.mode = Objects.requireNonNull(mode, "mode must not be null");
            return this;
        }

        /** Sets the maximum recursion depth (default 16). */
        public Builder maxDepth(int maxDepth) {
            if (maxDepth < 1) {
                throw new IllegalArgumentException("maxDepth must be >= 1, got: " + maxDepth);
            }
            this.maxDepth = maxDepth;
            return this;
        }

        /** Whether to trim leading/trailing whitespace when reading secret files (default {@code true}). */
        public Builder trimFileContent(boolean trimFileContent) {
            this.trimFileContent = trimFileContent;
            return this;
        }

        public SecretPlaceholderResolver build() {
            return new SecretPlaceholderResolver(this);
        }
    }
}
