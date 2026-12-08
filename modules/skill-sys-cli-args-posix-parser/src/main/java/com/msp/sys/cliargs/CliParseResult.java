package com.msp.sys.cliargs;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;

/**
 * Immutable result of parsing POSIX/GNU command-line arguments.
 */
public final class CliParseResult {

    private final String subcommand;
    private final Set<String> flags;
    private final Map<String, List<String>> options;
    private final List<String> positionals;
    private final Map<String, String> aliasToCanonical;

    CliParseResult(
            String subcommand,
            Set<String> flags,
            Map<String, List<String>> options,
            List<String> positionals,
            Map<String, String> aliasToCanonical) {
        this.subcommand = subcommand;
        this.flags = Collections.unmodifiableSet(new LinkedHashSet<>(flags));
        Map<String, List<String>> copy = new LinkedHashMap<>();
        options.forEach((k, v) -> copy.put(k, List.copyOf(v)));
        this.options = Collections.unmodifiableMap(copy);
        this.positionals = List.copyOf(positionals);
        this.aliasToCanonical = Map.copyOf(aliasToCanonical);
    }

    /**
     * Returns the detected subcommand, if any.
     */
    public Optional<String> subcommand() {
        return Optional.ofNullable(subcommand);
    }

    /**
     * Returns {@code true} if the specified flag (long or short name) was enabled.
     */
    public boolean hasFlag(String name) {
        Objects.requireNonNull(name, "name must not be null");
        String canonical = aliasToCanonical.getOrDefault(name, name);
        return flags.contains(canonical) || flags.contains(name);
    }

    /**
     * Returns the last value provided for {@code name} (long or short name), if present.
     */
    public Optional<String> option(String name) {
        List<String> values = optionValues(name);
        return values.isEmpty() ? Optional.empty() : Optional.of(values.get(values.size() - 1));
    }

    /**
     * Returns all values provided for a repeatable option (in argument order).
     */
    public List<String> optionValues(String name) {
        Objects.requireNonNull(name, "name must not be null");
        String canonical = aliasToCanonical.getOrDefault(name, name);
        List<String> values = options.get(canonical);
        if (values == null) {
            values = options.get(name);
        }
        return values == null ? List.of() : values;
    }

    /**
     * Returns the option value or {@code fallback} if not present.
     */
    public String optionOrDefault(String name, String fallback) {
        return option(name).orElse(fallback);
    }

    public Set<String> allFlags() {
        return flags;
    }

    public Map<String, List<String>> allOptions() {
        return options;
    }

    public List<String> positionals() {
        return positionals;
    }
}
