package com.msp.sys.cliargs;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

/**
 * POSIX/GNU command-line argument parser.
 *
 * <p>Supports:
 * <ul>
 *   <li>GNU long options: {@code --key=value}, {@code --key value} (schema-aware), {@code --flag}</li>
 *   <li>POSIX short flags & bundled flags: {@code -v}, {@code -abc}, {@code -o file.txt}, {@code -ofile.txt}, {@code -k=val}</li>
 *   <li>End-of-options separator: {@code --} (all subsequent tokens become positionals)</li>
 *   <li>Standalone {@code -} treated as positional argument (standard stdin/stdout convention)</li>
 *   <li>Subcommand detection (first non-option token before {@code --})</li>
 * </ul>
 */
public final class PosixCliParser {

    private final Map<String, OptionSpec> byLongName;
    private final Map<Character, OptionSpec> byShortName;
    private final List<OptionSpec> specs;
    private final Set<String> subcommands;
    private final boolean allowUnknownOptions;

    private PosixCliParser(
            List<OptionSpec> specs,
            Set<String> subcommands,
            boolean allowUnknownOptions) {
        this.specs = List.copyOf(specs);
        this.subcommands = Set.copyOf(subcommands);
        this.allowUnknownOptions = allowUnknownOptions;
        this.byLongName = new LinkedHashMap<>();
        this.byShortName = new LinkedHashMap<>();
        for (OptionSpec spec : specs) {
            if (spec.longName() != null) {
                byLongName.put(spec.longName(), spec);
            }
            if (spec.shortName() != null) {
                byShortName.put(spec.shortName(), spec);
            }
        }
    }

    /**
     * Creates a new schema-aware parser builder.
     */
    public static Builder builder() {
        return new Builder();
    }

    /**
     * Parses arguments in schema-free mode (all unknown options allowed).
     */
    public static CliParseResult parse(String... args) {
        Objects.requireNonNull(args, "args must not be null");
        return builder().allowUnknownOptions(true).build().parseArgs(Arrays.asList(args));
    }

    /**
     * Parses arguments in schema-free mode (all unknown options allowed).
     */
    public static CliParseResult parse(List<String> args) {
        Objects.requireNonNull(args, "args must not be null");
        return builder().allowUnknownOptions(true).build().parseArgs(args);
    }

    /**
     * Parses the given arguments according to this parser's configuration.
     */
    public CliParseResult parseArgs(String... args) {
        Objects.requireNonNull(args, "args must not be null");
        return parseArgs(Arrays.asList(args));
    }

    /**
     * Parses the given argument list according to this parser's configuration.
     */
    public CliParseResult parseArgs(List<String> args) {
        Objects.requireNonNull(args, "args must not be null");

        String detectedSubcommand = null;
        Set<String> flags = new LinkedHashSet<>();
        Map<String, List<String>> options = new LinkedHashMap<>();
        List<String> positionals = new ArrayList<>();
        Map<String, String> aliasToCanonical = new LinkedHashMap<>();

        for (OptionSpec spec : specs) {
            String canonical = spec.canonicalName();
            if (spec.longName() != null) {
                aliasToCanonical.put(spec.longName(), canonical);
            }
            if (spec.shortName() != null) {
                aliasToCanonical.put(String.valueOf(spec.shortName()), canonical);
            }
        }

        boolean optionsTerminated = false;

        for (int i = 0; i < args.size(); i++) {
            String arg = args.get(i);
            if (arg == null) {
                throw new IllegalArgumentException("Argument at index " + i + " must not be null");
            }

            if (optionsTerminated) {
                positionals.add(arg);
                continue;
            }

            if (arg.equals("--")) {
                optionsTerminated = true;
                continue;
            }

            if (arg.equals("-") || !arg.startsWith("-")) {
                if (detectedSubcommand == null && !subcommands.isEmpty() && subcommands.contains(arg)) {
                    detectedSubcommand = arg;
                } else {
                    positionals.add(arg);
                }
                continue;
            }

            if (arg.startsWith("--")) {
                String body = arg.substring(2);
                int eq = body.indexOf('=');
                if (eq >= 0) {
                    String name = body.substring(0, eq);
                    String value = body.substring(eq + 1);
                    if (name.isEmpty()) {
                        throw new IllegalArgumentException("Empty option name in: " + arg);
                    }
                    OptionSpec spec = byLongName.get(name);
                    if (spec == null && !allowUnknownOptions) {
                        throw new IllegalArgumentException("Unknown option: --" + name);
                    }
                    if (spec != null && !spec.takesValue()) {
                        throw new IllegalArgumentException("Flag --" + name + " does not accept a value");
                    }
                    String key = spec != null ? spec.canonicalName() : name;
                    options.computeIfAbsent(key, k -> new ArrayList<>()).add(value);
                } else {
                    String name = body;
                    OptionSpec spec = byLongName.get(name);
                    if (spec == null) {
                        if (!allowUnknownOptions) {
                            throw new IllegalArgumentException("Unknown option: --" + name);
                        }
                        flags.add(name);
                    } else if (spec.takesValue()) {
                        if (i + 1 >= args.size()) {
                            throw new IllegalArgumentException("Missing value for option: --" + name);
                        }
                        String value = args.get(++i);
                        options.computeIfAbsent(spec.canonicalName(), k -> new ArrayList<>()).add(value);
                    } else {
                        flags.add(spec.canonicalName());
                    }
                }
            } else {
                // Short option(s): -a, -abc, -o val, -oval, -k=val
                String cluster = arg.substring(1);
                if (cluster.length() >= 2 && cluster.charAt(1) == '=') {
                    char shortChar = cluster.charAt(0);
                    String value = cluster.substring(2);
                    OptionSpec spec = byShortName.get(shortChar);
                    if (spec == null && !allowUnknownOptions) {
                        throw new IllegalArgumentException("Unknown short option: -" + shortChar);
                    }
                    if (spec != null && !spec.takesValue()) {
                        throw new IllegalArgumentException("Flag -" + shortChar + " does not accept a value");
                    }
                    String key = spec != null ? spec.canonicalName() : String.valueOf(shortChar);
                    options.computeIfAbsent(key, k -> new ArrayList<>()).add(value);
                    continue;
                }

                for (int j = 0; j < cluster.length(); j++) {
                    char c = cluster.charAt(j);
                    OptionSpec spec = byShortName.get(c);
                    if (spec == null) {
                        if (!allowUnknownOptions) {
                            throw new IllegalArgumentException("Unknown short option: -" + c);
                        }
                        flags.add(String.valueOf(c));
                    } else if (spec.takesValue()) {
                        String value;
                        if (j + 1 < cluster.length()) {
                            // Attached value: e.g. -ofile.txt or -vofile.txt
                            value = cluster.substring(j + 1);
                            j = cluster.length(); // consume rest of cluster
                        } else {
                            if (i + 1 >= args.size()) {
                                throw new IllegalArgumentException("Missing value for option: -" + c);
                            }
                            value = args.get(++i);
                        }
                        options.computeIfAbsent(spec.canonicalName(), k -> new ArrayList<>()).add(value);
                    } else {
                        flags.add(spec.canonicalName());
                    }
                }
            }
        }

        // Apply defaults for omitted options
        for (OptionSpec spec : specs) {
            if (spec.takesValue() && spec.defaultValue() != null) {
                options.computeIfAbsent(spec.canonicalName(), k -> List.of(spec.defaultValue()));
            }
        }

        return new CliParseResult(detectedSubcommand, flags, options, positionals, aliasToCanonical);
    }

    public static final class Builder {
        private final List<OptionSpec> specs = new ArrayList<>();
        private final Set<String> subcommands = new LinkedHashSet<>();
        private boolean allowUnknownOptions = true;

        private Builder() {
        }

        public Builder flag(String longName, Character shortName, String description) {
            specs.add(OptionSpec.flag(longName, shortName, description));
            return this;
        }

        public Builder option(String longName, Character shortName, String defaultValue, String description) {
            specs.add(OptionSpec.option(longName, shortName, defaultValue, description));
            return this;
        }

        public Builder addSpec(OptionSpec spec) {
            specs.add(Objects.requireNonNull(spec, "spec must not be null"));
            return this;
        }

        public Builder subcommands(String... names) {
            Objects.requireNonNull(names, "names must not be null");
            for (String n : names) {
                if (n == null || n.isBlank()) {
                    throw new IllegalArgumentException("Subcommand name must not be blank");
                }
                subcommands.add(n);
            }
            return this;
        }

        public Builder allowUnknownOptions(boolean allow) {
            this.allowUnknownOptions = allow;
            return this;
        }

        public PosixCliParser build() {
            return new PosixCliParser(specs, subcommands, allowUnknownOptions);
        }
    }
}
