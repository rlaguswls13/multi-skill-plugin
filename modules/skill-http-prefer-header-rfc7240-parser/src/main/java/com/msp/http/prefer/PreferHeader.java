package com.msp.http.prefer;

import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.OptionalLong;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Pure Java 21 RFC 7240 {@code Prefer} HTTP request header parser and builder.
 * Supports standard preferences ({@code respond-async}, {@code return=representation}, {@code return=minimal},
 * {@code wait=N}, {@code handling=strict|lenient}) as well as arbitrary custom preferences and parameters.
 */
public record PreferHeader(List<Preference> preferences) {

    public static final PreferHeader EMPTY = new PreferHeader(List.of());

    public PreferHeader {
        Objects.requireNonNull(preferences, "preferences must not be null");
        preferences = List.copyOf(preferences);
    }

    public static Builder builder() {
        return new Builder();
    }

    /**
     * Parses a single {@code Prefer} header value.
     */
    public static PreferHeader parse(String headerValue) {
        if (headerValue == null || headerValue.isBlank()) {
            return EMPTY;
        }
        return new PreferHeader(parsePreferences(headerValue));
    }

    /**
     * Parses and combines multiple {@code Prefer} header lines in declaration order.
     */
    public static PreferHeader parseAll(Collection<String> headerValues) {
        if (headerValues == null || headerValues.isEmpty()) {
            return EMPTY;
        }
        List<Preference> all = new ArrayList<>();
        for (String hv : headerValues) {
            if (hv != null && !hv.isBlank()) {
                all.addAll(parsePreferences(hv));
            }
        }
        return all.isEmpty() ? EMPTY : new PreferHeader(all);
    }

    /**
     * Returns the first matching preference per RFC 7240 §2 (first occurrence takes precedence).
     */
    public Optional<Preference> get(String name) {
        if (name == null) {
            return Optional.empty();
        }
        String norm = name.trim().toLowerCase(Locale.ROOT);
        for (Preference p : preferences) {
            if (p.name().equals(norm)) {
                return Optional.of(p);
            }
        }
        return Optional.empty();
    }

    public boolean has(String name) {
        return get(name).isPresent();
    }

    /**
     * RFC 7240 §4.1: {@code respond-async} preference.
     */
    public boolean respondAsync() {
        return has("respond-async");
    }

    /**
     * RFC 7240 §4.2: {@code return=representation} or {@code return=minimal}.
     */
    public Optional<ReturnPreference> returnPreference() {
        return get("return").flatMap(p -> ReturnPreference.fromValue(p.value()));
    }

    /**
     * RFC 7240 §4.3: {@code wait=<delta-seconds>} (non-negative integer).
     */
    public OptionalLong waitSeconds() {
        Optional<Preference> pref = get("wait");
        if (pref.isEmpty() || pref.get().value() == null) {
            return OptionalLong.empty();
        }
        String raw = pref.get().value().trim();
        try {
            long seconds = Long.parseLong(raw);
            return seconds >= 0 ? OptionalLong.of(seconds) : OptionalLong.empty();
        } catch (NumberFormatException e) {
            return OptionalLong.empty();
        }
    }

    /**
     * RFC 7240 §4.4: {@code handling=strict} or {@code handling=lenient}.
     */
    public Optional<HandlingPreference> handlingPreference() {
        return get("handling").flatMap(p -> HandlingPreference.fromValue(p.value()));
    }

    /**
     * Builds a {@link PreferenceAppliedHeader} containing the subset of requested preferences
     * that the server actually honored (preserving request values, omitting parameters per RFC 7240 §3).
     */
    public PreferenceAppliedHeader toPreferenceApplied(Collection<String> appliedPreferenceNames) {
        Objects.requireNonNull(appliedPreferenceNames, "appliedPreferenceNames must not be null");
        Set<String> normalizedSet = appliedPreferenceNames.stream()
                .filter(Objects::nonNull)
                .map(s -> s.trim().toLowerCase(Locale.ROOT))
                .collect(Collectors.toSet());

        List<Preference> applied = new ArrayList<>();
        Set<String> seen = new java.util.HashSet<>();
        for (Preference p : preferences) {
            if (normalizedSet.contains(p.name()) && seen.add(p.name())) {
                applied.add(Preference.of(p.name(), p.value()));
            }
        }
        return new PreferenceAppliedHeader(applied);
    }

    public String toHeaderValue() {
        return preferences.stream()
                .map(Preference::toHeaderToken)
                .collect(Collectors.joining(", "));
    }

    // ==================== RFC 7240 Lexer ====================

    private static List<Preference> parsePreferences(String input) {
        List<Preference> result = new ArrayList<>();
        int len = input.length();
        int i = 0;

        while (i < len) {
            i = skipWsAndCommas(input, i);
            if (i >= len) {
                break;
            }

            // Read preference name token
            int nameStart = i;
            while (i < len && !isDelimiter(input.charAt(i))) {
                i++;
            }
            String name = input.substring(nameStart, i).trim();
            if (name.isEmpty()) {
                throw new IllegalArgumentException("Expected preference name at index " + nameStart + " in: " + input);
            }

            i = skipWs(input, i);
            String value = null;
            if (i < len && input.charAt(i) == '=') {
                i = skipWs(input, i + 1);
                ParseWordResult word = readWord(input, i);
                value = word.value;
                i = word.nextIndex;
                i = skipWs(input, i);
            }

            Map<String, String> params = new LinkedHashMap<>();
            while (i < len && input.charAt(i) == ';') {
                i = skipWs(input, i + 1);
                if (i >= len || input.charAt(i) == ',') {
                    break;
                }
                if (input.charAt(i) == ';') {
                    continue;
                }
                int pStart = i;
                while (i < len && !isDelimiter(input.charAt(i))) {
                    i++;
                }
                String paramName = input.substring(pStart, i).trim();
                if (paramName.isEmpty()) {
                    throw new IllegalArgumentException("Expected parameter name at index " + pStart + " in: " + input);
                }
                i = skipWs(input, i);
                String paramValue = "";
                if (i < len && input.charAt(i) == '=') {
                    i = skipWs(input, i + 1);
                    ParseWordResult word = readWord(input, i);
                    paramValue = word.value;
                    i = word.nextIndex;
                    i = skipWs(input, i);
                }
                params.putIfAbsent(paramName.toLowerCase(Locale.ROOT), paramValue);
            }

            if (i < len && input.charAt(i) != ',') {
                throw new IllegalArgumentException("Unexpected character '" + input.charAt(i) + "' at index " + i);
            }
            if (i < len && input.charAt(i) == ',') {
                i++;
            }

            result.add(new Preference(name, value, params));
        }

        return result;
    }

    private record ParseWordResult(String value, int nextIndex) {
    }

    private static ParseWordResult readWord(String input, int start) {
        int len = input.length();
        if (start >= len) {
            return new ParseWordResult("", start);
        }
        if (input.charAt(start) == '"') {
            StringBuilder sb = new StringBuilder();
            int i = start + 1;
            boolean closed = false;
            while (i < len) {
                char c = input.charAt(i);
                if (c == '\\' && i + 1 < len) {
                    sb.append(input.charAt(i + 1));
                    i += 2;
                } else if (c == '"') {
                    closed = true;
                    i++;
                    break;
                } else {
                    sb.append(c);
                    i++;
                }
            }
            if (!closed) {
                throw new IllegalArgumentException("Unterminated quoted-string in Prefer header");
            }
            return new ParseWordResult(sb.toString(), i);
        }

        int i = start;
        while (i < len && input.charAt(i) != ',' && input.charAt(i) != ';'
                && input.charAt(i) != ' ' && input.charAt(i) != '\t') {
            i++;
        }
        return new ParseWordResult(input.substring(start, i), i);
    }

    private static boolean isDelimiter(char c) {
        return c == '=' || c == ';' || c == ',' || c == ' ' || c == '\t';
    }

    private static int skipWs(String s, int i) {
        while (i < s.length() && (s.charAt(i) == ' ' || s.charAt(i) == '\t')) {
            i++;
        }
        return i;
    }

    private static int skipWsAndCommas(String s, int i) {
        while (i < s.length() && (s.charAt(i) == ' ' || s.charAt(i) == '\t' || s.charAt(i) == ',')) {
            i++;
        }
        return i;
    }

    public static final class Builder {
        private final List<Preference> list = new ArrayList<>();

        public Builder respondAsync() {
            list.add(Preference.of("respond-async"));
            return this;
        }

        public Builder returnPreference(ReturnPreference rp) {
            Objects.requireNonNull(rp, "returnPreference must not be null");
            list.add(Preference.of("return", rp.token()));
            return this;
        }

        public Builder handling(HandlingPreference hp) {
            Objects.requireNonNull(hp, "handling must not be null");
            list.add(Preference.of("handling", hp.token()));
            return this;
        }

        public Builder waitSeconds(long seconds) {
            if (seconds < 0) {
                throw new IllegalArgumentException("wait seconds must be >= 0");
            }
            list.add(Preference.of("wait", Long.toString(seconds)));
            return this;
        }

        public Builder custom(String name, String value, Map<String, String> parameters) {
            list.add(Preference.of(name, value, parameters));
            return this;
        }

        public Builder custom(String name, String value) {
            list.add(Preference.of(name, value));
            return this;
        }

        public PreferHeader build() {
            return new PreferHeader(list);
        }
    }
}
