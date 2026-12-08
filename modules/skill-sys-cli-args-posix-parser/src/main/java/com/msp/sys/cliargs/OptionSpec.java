package com.msp.sys.cliargs;

/**
 * Specification for a CLI flag or value-taking option.
 *
 * @param longName     optional GNU-style long name without leading {@code --} (e.g. {@code "output"})
 * @param shortName    optional POSIX single-character short name without leading {@code -} (e.g. {@code 'o'})
 * @param takesValue   {@code true} if the option consumes a value argument; {@code false} for boolean flags
 * @param defaultValue optional default value applied when the option is not passed
 * @param description  human-readable description
 */
public record OptionSpec(
        String longName,
        Character shortName,
        boolean takesValue,
        String defaultValue,
        String description
) {
    public OptionSpec {
        if ((longName == null || longName.isBlank()) && shortName == null) {
            throw new IllegalArgumentException("At least one of longName or shortName must be specified");
        }
        if (longName != null && (longName.startsWith("-") || longName.contains("="))) {
            throw new IllegalArgumentException("longName must not start with '-' or contain '=': " + longName);
        }
        if (shortName != null && (shortName == '-' || shortName == '=' || Character.isWhitespace(shortName))) {
            throw new IllegalArgumentException("Invalid shortName: " + shortName);
        }
        description = description == null ? "" : description;
    }

    /**
     * Canonical key used to store/query this option in {@link CliParseResult}.
     */
    public String canonicalName() {
        return longName != null && !longName.isBlank() ? longName : String.valueOf(shortName);
    }

    public static OptionSpec flag(String longName, Character shortName, String description) {
        return new OptionSpec(longName, shortName, false, null, description);
    }

    public static OptionSpec option(String longName, Character shortName, String defaultValue, String description) {
        return new OptionSpec(longName, shortName, true, defaultValue, description);
    }
}
