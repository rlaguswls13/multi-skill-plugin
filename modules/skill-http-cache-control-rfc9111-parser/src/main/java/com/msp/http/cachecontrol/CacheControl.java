package com.msp.http.cachecontrol;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.OptionalLong;

/**
 * Immutable RFC 9111 HTTP Cache-Control directive model with parser and builder.
 */
public final class CacheControl {

    private final boolean noCache;
    private final List<String> noCacheFields;
    private final boolean noStore;
    private final boolean noTransform;
    private final boolean onlyIfCached;
    private final boolean mustRevalidate;
    private final boolean proxyRevalidate;
    private final boolean mustUnderstand;
    private final boolean isPublic;
    private final boolean isPrivate;
    private final List<String> privateFields;
    private final boolean immutable;
    private final Long maxAge;
    private final Long sMaxAge;
    private final boolean maxStaleAny;
    private final Long maxStale;
    private final Long minFresh;
    private final Long staleWhileRevalidate;
    private final Long staleIfError;
    private final Map<String, Optional<String>> extensions;

    private CacheControl(Builder builder) {
        this.noCache = builder.noCache;
        this.noCacheFields = List.copyOf(builder.noCacheFields);
        this.noStore = builder.noStore;
        this.noTransform = builder.noTransform;
        this.onlyIfCached = builder.onlyIfCached;
        this.mustRevalidate = builder.mustRevalidate;
        this.proxyRevalidate = builder.proxyRevalidate;
        this.mustUnderstand = builder.mustUnderstand;
        this.isPublic = builder.isPublic;
        this.isPrivate = builder.isPrivate;
        this.privateFields = List.copyOf(builder.privateFields);
        this.immutable = builder.immutable;
        this.maxAge = builder.maxAge;
        this.sMaxAge = builder.sMaxAge;
        this.maxStaleAny = builder.maxStaleAny;
        this.maxStale = builder.maxStale;
        this.minFresh = builder.minFresh;
        this.staleWhileRevalidate = builder.staleWhileRevalidate;
        this.staleIfError = builder.staleIfError;
        this.extensions = Collections.unmodifiableMap(new LinkedHashMap<>(builder.extensions));
    }

    public static Builder builder() {
        return new Builder();
    }

    public static CacheControl empty() {
        return new Builder().build();
    }

    /**
     * Parses an RFC 9111 Cache-Control header value.
     *
     * @param header raw Cache-Control header value (null or blank produces an empty CacheControl)
     * @return parsed {@link CacheControl}
     * @throws IllegalArgumentException if a delta-seconds directive has a non-numeric or negative value
     */
    public static CacheControl parse(String header) {
        if (header == null || header.isBlank()) {
            return empty();
        }
        Builder builder = builder();
        for (String token : splitDirectives(header)) {
            String trimmed = token.trim();
            if (trimmed.isEmpty()) {
                continue;
            }
            int eqIdx = trimmed.indexOf('=');
            String name;
            String rawValue = null;
            if (eqIdx >= 0) {
                name = trimmed.substring(0, eqIdx).trim().toLowerCase(Locale.ROOT);
                rawValue = unquote(trimmed.substring(eqIdx + 1).trim());
            } else {
                name = trimmed.toLowerCase(Locale.ROOT);
            }
            if (name.isEmpty()) {
                continue;
            }
            switch (name) {
                case "no-cache" -> {
                    builder.noCache(true);
                    if (rawValue != null && !rawValue.isBlank()) {
                        builder.noCacheFields(splitFieldNames(rawValue));
                    }
                }
                case "no-store" -> builder.noStore(true);
                case "no-transform" -> builder.noTransform(true);
                case "only-if-cached" -> builder.onlyIfCached(true);
                case "must-revalidate" -> builder.mustRevalidate(true);
                case "proxy-revalidate" -> builder.proxyRevalidate(true);
                case "must-understand" -> builder.mustUnderstand(true);
                case "public" -> builder.isPublic(true);
                case "private" -> {
                    builder.isPrivate(true);
                    if (rawValue != null && !rawValue.isBlank()) {
                        builder.privateFields(splitFieldNames(rawValue));
                    }
                }
                case "immutable" -> builder.immutable(true);
                case "max-age" -> builder.maxAge(parseDeltaSeconds("max-age", rawValue));
                case "s-maxage" -> builder.sMaxAge(parseDeltaSeconds("s-maxage", rawValue));
                case "max-stale" -> {
                    if (rawValue == null || rawValue.isEmpty()) {
                        builder.maxStaleAny(true);
                    } else {
                        builder.maxStale(parseDeltaSeconds("max-stale", rawValue));
                    }
                }
                case "min-fresh" -> builder.minFresh(parseDeltaSeconds("min-fresh", rawValue));
                case "stale-while-revalidate" ->
                        builder.staleWhileRevalidate(parseDeltaSeconds("stale-while-revalidate", rawValue));
                case "stale-if-error" ->
                        builder.staleIfError(parseDeltaSeconds("stale-if-error", rawValue));
                default -> builder.extension(name, rawValue);
            }
        }
        return builder.build();
    }

    private static List<String> splitDirectives(String header) {
        List<String> parts = new ArrayList<>();
        StringBuilder current = new StringBuilder();
        boolean inQuotes = false;
        boolean escaped = false;
        for (int i = 0; i < header.length(); i++) {
            char c = header.charAt(i);
            if (escaped) {
                current.append(c);
                escaped = false;
            } else if (c == '\\' && inQuotes) {
                current.append(c);
                escaped = true;
            } else if (c == '"') {
                inQuotes = !inQuotes;
                current.append(c);
            } else if (c == ',' && !inQuotes) {
                parts.add(current.toString());
                current.setLength(0);
            } else {
                current.append(c);
            }
        }
        if (!current.isEmpty()) {
            parts.add(current.toString());
        }
        return parts;
    }

    private static String unquote(String value) {
        if (value.length() >= 2 && value.startsWith("\"") && value.endsWith("\"")) {
            String inner = value.substring(1, value.length() - 1);
            StringBuilder sb = new StringBuilder(inner.length());
            boolean escaped = false;
            for (int i = 0; i < inner.length(); i++) {
                char c = inner.charAt(i);
                if (escaped) {
                    sb.append(c);
                    escaped = false;
                } else if (c == '\\') {
                    escaped = true;
                } else {
                    sb.append(c);
                }
            }
            return sb.toString();
        }
        return value;
    }

    private static List<String> splitFieldNames(String value) {
        List<String> fields = new ArrayList<>();
        for (String part : value.split(",")) {
            String trimmed = part.trim();
            if (!trimmed.isEmpty()) {
                fields.add(trimmed);
            }
        }
        return fields;
    }

    private static long parseDeltaSeconds(String directive, String rawValue) {
        if (rawValue == null || rawValue.isEmpty()) {
            throw new IllegalArgumentException("Directive '" + directive + "' requires a non-negative delta-seconds value");
        }
        for (int i = 0; i < rawValue.length(); i++) {
            char c = rawValue.charAt(i);
            if (c < '0' || c > '9') {
                throw new IllegalArgumentException(
                        "Invalid delta-seconds for '" + directive + "': " + rawValue);
            }
        }
        try {
            return Long.parseLong(rawValue);
        } catch (NumberFormatException ex) {
            // RFC 9111 §1.2.2: values exceeding storage capacity may be represented as max representable value
            return Integer.MAX_VALUE;
        }
    }

    public boolean isNoCache() {
        return noCache;
    }

    public List<String> noCacheFields() {
        return noCacheFields;
    }

    public boolean isNoStore() {
        return noStore;
    }

    public boolean isNoTransform() {
        return noTransform;
    }

    public boolean isOnlyIfCached() {
        return onlyIfCached;
    }

    public boolean isMustRevalidate() {
        return mustRevalidate;
    }

    public boolean isProxyRevalidate() {
        return proxyRevalidate;
    }

    public boolean isMustUnderstand() {
        return mustUnderstand;
    }

    public boolean isPublic() {
        return isPublic;
    }

    public boolean isPrivate() {
        return isPrivate;
    }

    public List<String> privateFields() {
        return privateFields;
    }

    public boolean isImmutable() {
        return immutable;
    }

    public OptionalLong maxAge() {
        return maxAge == null ? OptionalLong.empty() : OptionalLong.of(maxAge);
    }

    public OptionalLong sMaxAge() {
        return sMaxAge == null ? OptionalLong.empty() : OptionalLong.of(sMaxAge);
    }

    public boolean isMaxStaleAny() {
        return maxStaleAny;
    }

    public OptionalLong maxStale() {
        return maxStale == null ? OptionalLong.empty() : OptionalLong.of(maxStale);
    }

    public OptionalLong minFresh() {
        return minFresh == null ? OptionalLong.empty() : OptionalLong.of(minFresh);
    }

    public OptionalLong staleWhileRevalidate() {
        return staleWhileRevalidate == null ? OptionalLong.empty() : OptionalLong.of(staleWhileRevalidate);
    }

    public OptionalLong staleIfError() {
        return staleIfError == null ? OptionalLong.empty() : OptionalLong.of(staleIfError);
    }

    public Map<String, Optional<String>> extensions() {
        return extensions;
    }

    /**
     * Formats this CacheControl into a canonical RFC 9111 header value string.
     */
    public String toHeaderValue() {
        List<String> directives = new ArrayList<>();
        if (isPublic) {
            directives.add("public");
        }
        if (isPrivate) {
            if (privateFields.isEmpty()) {
                directives.add("private");
            } else {
                directives.add("private=\"" + String.join(", ", privateFields) + "\"");
            }
        }
        if (noCache) {
            if (noCacheFields.isEmpty()) {
                directives.add("no-cache");
            } else {
                directives.add("no-cache=\"" + String.join(", ", noCacheFields) + "\"");
            }
        }
        if (noStore) {
            directives.add("no-store");
        }
        if (noTransform) {
            directives.add("no-transform");
        }
        if (onlyIfCached) {
            directives.add("only-if-cached");
        }
        if (mustUnderstand) {
            directives.add("must-understand");
        }
        if (maxAge != null) {
            directives.add("max-age=" + maxAge);
        }
        if (sMaxAge != null) {
            directives.add("s-maxage=" + sMaxAge);
        }
        if (maxStale != null) {
            directives.add("max-stale=" + maxStale);
        } else if (maxStaleAny) {
            directives.add("max-stale");
        }
        if (minFresh != null) {
            directives.add("min-fresh=" + minFresh);
        }
        if (staleWhileRevalidate != null) {
            directives.add("stale-while-revalidate=" + staleWhileRevalidate);
        }
        if (staleIfError != null) {
            directives.add("stale-if-error=" + staleIfError);
        }
        if (mustRevalidate) {
            directives.add("must-revalidate");
        }
        if (proxyRevalidate) {
            directives.add("proxy-revalidate");
        }
        if (immutable) {
            directives.add("immutable");
        }
        for (Map.Entry<String, Optional<String>> entry : extensions.entrySet()) {
            if (entry.getValue().isPresent()) {
                String val = entry.getValue().get();
                if (needsQuoting(val)) {
                    directives.add(entry.getKey() + "=\"" + val.replace("\"", "\\\"") + "\"");
                } else {
                    directives.add(entry.getKey() + "=" + val);
                }
            } else {
                directives.add(entry.getKey());
            }
        }
        return String.join(", ", directives);
    }

    private static boolean needsQuoting(String val) {
        for (int i = 0; i < val.length(); i++) {
            char c = val.charAt(i);
            if (c == ' ' || c == ',' || c == '"' || c == ';') {
                return true;
            }
        }
        return false;
    }

    @Override
    public String toString() {
        return toHeaderValue();
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof CacheControl that)) return false;
        return noCache == that.noCache
                && noStore == that.noStore
                && noTransform == that.noTransform
                && onlyIfCached == that.onlyIfCached
                && mustRevalidate == that.mustRevalidate
                && proxyRevalidate == that.proxyRevalidate
                && mustUnderstand == that.mustUnderstand
                && isPublic == that.isPublic
                && isPrivate == that.isPrivate
                && immutable == that.immutable
                && maxStaleAny == that.maxStaleAny
                && Objects.equals(noCacheFields, that.noCacheFields)
                && Objects.equals(privateFields, that.privateFields)
                && Objects.equals(maxAge, that.maxAge)
                && Objects.equals(sMaxAge, that.sMaxAge)
                && Objects.equals(maxStale, that.maxStale)
                && Objects.equals(minFresh, that.minFresh)
                && Objects.equals(staleWhileRevalidate, that.staleWhileRevalidate)
                && Objects.equals(staleIfError, that.staleIfError)
                && Objects.equals(extensions, that.extensions);
    }

    @Override
    public int hashCode() {
        return Objects.hash(noCache, noCacheFields, noStore, noTransform, onlyIfCached,
                mustRevalidate, proxyRevalidate, mustUnderstand, isPublic, isPrivate,
                privateFields, immutable, maxAge, sMaxAge, maxStaleAny, maxStale,
                minFresh, staleWhileRevalidate, staleIfError, extensions);
    }

    public static final class Builder {
        private boolean noCache;
        private List<String> noCacheFields = List.of();
        private boolean noStore;
        private boolean noTransform;
        private boolean onlyIfCached;
        private boolean mustRevalidate;
        private boolean proxyRevalidate;
        private boolean mustUnderstand;
        private boolean isPublic;
        private boolean isPrivate;
        private List<String> privateFields = List.of();
        private boolean immutable;
        private Long maxAge;
        private Long sMaxAge;
        private boolean maxStaleAny;
        private Long maxStale;
        private Long minFresh;
        private Long staleWhileRevalidate;
        private Long staleIfError;
        private final Map<String, Optional<String>> extensions = new LinkedHashMap<>();

        public Builder noCache(boolean noCache) {
            this.noCache = noCache;
            return this;
        }

        public Builder noCacheFields(List<String> fields) {
            this.noCacheFields = Objects.requireNonNull(fields, "fields");
            return this;
        }

        public Builder noStore(boolean noStore) {
            this.noStore = noStore;
            return this;
        }

        public Builder noTransform(boolean noTransform) {
            this.noTransform = noTransform;
            return this;
        }

        public Builder onlyIfCached(boolean onlyIfCached) {
            this.onlyIfCached = onlyIfCached;
            return this;
        }

        public Builder mustRevalidate(boolean mustRevalidate) {
            this.mustRevalidate = mustRevalidate;
            return this;
        }

        public Builder proxyRevalidate(boolean proxyRevalidate) {
            this.proxyRevalidate = proxyRevalidate;
            return this;
        }

        public Builder mustUnderstand(boolean mustUnderstand) {
            this.mustUnderstand = mustUnderstand;
            return this;
        }

        public Builder isPublic(boolean isPublic) {
            this.isPublic = isPublic;
            return this;
        }

        public Builder isPrivate(boolean isPrivate) {
            this.isPrivate = isPrivate;
            return this;
        }

        public Builder privateFields(List<String> fields) {
            this.privateFields = Objects.requireNonNull(fields, "fields");
            return this;
        }

        public Builder immutable(boolean immutable) {
            this.immutable = immutable;
            return this;
        }

        public Builder maxAge(long seconds) {
            requireNonNegative("max-age", seconds);
            this.maxAge = seconds;
            return this;
        }

        public Builder sMaxAge(long seconds) {
            requireNonNegative("s-maxage", seconds);
            this.sMaxAge = seconds;
            return this;
        }

        public Builder maxStaleAny(boolean maxStaleAny) {
            this.maxStaleAny = maxStaleAny;
            return this;
        }

        public Builder maxStale(long seconds) {
            requireNonNegative("max-stale", seconds);
            this.maxStale = seconds;
            return this;
        }

        public Builder minFresh(long seconds) {
            requireNonNegative("min-fresh", seconds);
            this.minFresh = seconds;
            return this;
        }

        public Builder staleWhileRevalidate(long seconds) {
            requireNonNegative("stale-while-revalidate", seconds);
            this.staleWhileRevalidate = seconds;
            return this;
        }

        public Builder staleIfError(long seconds) {
            requireNonNegative("stale-if-error", seconds);
            this.staleIfError = seconds;
            return this;
        }

        public Builder extension(String name, String value) {
            Objects.requireNonNull(name, "name");
            this.extensions.put(name.toLowerCase(Locale.ROOT), Optional.ofNullable(value));
            return this;
        }

        private static void requireNonNegative(String directive, long seconds) {
            if (seconds < 0) {
                throw new IllegalArgumentException("Directive '" + directive + "' must be >= 0, got: " + seconds);
            }
        }

        public CacheControl build() {
            return new CacheControl(this);
        }
    }
}
