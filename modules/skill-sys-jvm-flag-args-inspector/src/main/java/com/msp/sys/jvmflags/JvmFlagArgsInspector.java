package com.msp.sys.jvmflags;

import java.lang.management.ManagementFactory;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Pure Java JVM input arguments inspector.
 * Parses {@code -Dkey=value}, {@code -XX:+Flag}, {@code -XX:-Flag}, {@code -XX:Key=Value},
 * and {@code -Xms}/{@code -Xmx} memory sizing flags.
 */
public final class JvmFlagArgsInspector {

    public record ParsedJvmArgs(
            Map<String, String> systemProperties,
            Map<String, Boolean> booleanXxFlags,
            Map<String, String> valuedXxFlags,
            String xms,
            String xmx,
            List<String> otherArgs
    ) {
        public ParsedJvmArgs {
            systemProperties = Collections.unmodifiableMap(new LinkedHashMap<>(systemProperties));
            booleanXxFlags = Collections.unmodifiableMap(new LinkedHashMap<>(booleanXxFlags));
            valuedXxFlags = Collections.unmodifiableMap(new LinkedHashMap<>(valuedXxFlags));
            otherArgs = List.copyOf(otherArgs);
        }

        public Optional<Boolean> isXxEnabled(String flagName) {
            return Optional.ofNullable(booleanXxFlags.get(flagName));
        }
    }

    private JvmFlagArgsInspector() {
    }

    public static ParsedJvmArgs inspectCurrentJvm() {
        return parse(ManagementFactory.getRuntimeMXBean().getInputArguments());
    }

    public static ParsedJvmArgs parse(List<String> args) {
        Map<String, String> sysProps = new LinkedHashMap<>();
        Map<String, Boolean> boolXx = new LinkedHashMap<>();
        Map<String, String> valXx = new LinkedHashMap<>();
        List<String> other = new ArrayList<>();
        String xms = null;
        String xmx = null;

        if (args != null) {
            for (String arg : args) {
                if (arg == null || arg.isBlank()) continue;
                if (arg.startsWith("-D")) {
                    int eq = arg.indexOf('=');
                    if (eq > 2) {
                        sysProps.put(arg.substring(2, eq), arg.substring(eq + 1));
                    } else {
                        sysProps.put(arg.substring(2), "");
                    }
                } else if (arg.startsWith("-XX:+")) {
                    boolXx.put(arg.substring(5), true);
                } else if (arg.startsWith("-XX:-")) {
                    boolXx.put(arg.substring(5), false);
                } else if (arg.startsWith("-XX:")) {
                    int eq = arg.indexOf('=');
                    if (eq > 4) {
                        valXx.put(arg.substring(4, eq), arg.substring(eq + 1));
                    } else {
                        other.add(arg);
                    }
                } else if (arg.startsWith("-Xms")) {
                    xms = arg.substring(4);
                } else if (arg.startsWith("-Xmx")) {
                    xmx = arg.substring(4);
                } else {
                    other.add(arg);
                }
            }
        }
        return new ParsedJvmArgs(sysProps, boolXx, valXx, xms, xmx, other);
    }
}
