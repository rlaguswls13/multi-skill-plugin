package com.msp.http.prefer;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.stream.Collectors;

/**
 * RFC 7240 §3 HTTP {@code Preference-Applied} response header representation.
 * Per RFC 7240 §3, {@code Preference-Applied} lists applied preference tokens and their values,
 * omitting preference parameters.
 */
public record PreferenceAppliedHeader(List<Preference> appliedPreferences) {

    public static final PreferenceAppliedHeader EMPTY = new PreferenceAppliedHeader(List.of());

    public PreferenceAppliedHeader {
        Objects.requireNonNull(appliedPreferences, "appliedPreferences must not be null");
        appliedPreferences = List.copyOf(appliedPreferences);
    }

    public static PreferenceAppliedHeader parse(String headerValue) {
        if (headerValue == null || headerValue.isBlank()) {
            return EMPTY;
        }
        PreferHeader parsed = PreferHeader.parse(headerValue);
        List<Preference> stripped = parsed.preferences().stream()
                .map(p -> Preference.of(p.name(), p.value()))
                .toList();
        return new PreferenceAppliedHeader(stripped);
    }

    public boolean isApplied(String preferenceName) {
        return get(preferenceName).isPresent();
    }

    public Optional<Preference> get(String preferenceName) {
        if (preferenceName == null) {
            return Optional.empty();
        }
        String norm = preferenceName.trim().toLowerCase(Locale.ROOT);
        for (Preference p : appliedPreferences) {
            if (p.name().equals(norm)) {
                return Optional.of(p);
            }
        }
        return Optional.empty();
    }

    public Map<String, String> asMap() {
        Map<String, String> map = new LinkedHashMap<>();
        for (Preference p : appliedPreferences) {
            map.putIfAbsent(p.name(), p.value() == null ? "" : p.value());
        }
        return map;
    }

    public String toHeaderValue() {
        return appliedPreferences.stream()
                .map(Preference::toAppliedToken)
                .collect(Collectors.joining(", "));
    }
}
