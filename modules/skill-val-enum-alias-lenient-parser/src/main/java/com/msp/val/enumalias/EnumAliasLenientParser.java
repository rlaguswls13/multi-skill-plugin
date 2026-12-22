package com.msp.val.enumalias;

import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;

/**
 * Lenient Enum parser normalizing case, whitespace, hyphens, and underscores while supporting
 * custom business code/alias mappings (e.g., {@code "in-progress"} or {@code "02"} -> {@code IN_PROGRESS}).
 */
public final class EnumAliasLenientParser<E extends Enum<E>> {

    private final Class<E> enumType;
    private final Map<String, E> lookup = new HashMap<>();

    public EnumAliasLenientParser(Class<E> enumType) {
        this.enumType = Objects.requireNonNull(enumType, "enumType cannot be null");
        for (E constant : enumType.getEnumConstants()) {
            lookup.put(normalize(constant.name()), constant);
        }
    }

    public EnumAliasLenientParser<E> alias(E target, String... aliases) {
        Objects.requireNonNull(target, "target cannot be null");
        for (String a : aliases) {
            if (a != null && !a.isBlank()) {
                lookup.put(normalize(a), target);
            }
        }
        return this;
    }

    public Optional<E> parse(String raw) {
        if (raw == null || raw.isBlank()) {
            return Optional.empty();
        }
        return Optional.ofNullable(lookup.get(normalize(raw)));
    }

    public E parseOrDefault(String raw, E fallback) {
        return parse(raw).orElse(fallback);
    }

    public E parseOrThrow(String raw) {
        return parse(raw).orElseThrow(() ->
                new IllegalArgumentException("Unknown value '" + raw + "' for enum " + enumType.getSimpleName()));
    }

    private static String normalize(String s) {
        return s.trim().toUpperCase(Locale.ROOT).replaceAll("[\\s\\-_]+", "");
    }
}
