package com.msp.sys.ttyprompt;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.PrintWriter;
import java.util.List;
import java.util.Locale;
import java.util.Objects;

/**
 * Injectable CLI interactive prompt helper supporting text input with defaults,
 * yes/no confirmation, numbered option selection, and secret masking.
 */
public final class StdinTtyPromptHelper {

    private final BufferedReader in;
    private final PrintWriter out;

    public StdinTtyPromptHelper(BufferedReader in, PrintWriter out) {
        this.in = Objects.requireNonNull(in, "in cannot be null");
        this.out = Objects.requireNonNull(out, "out cannot be null");
    }

    public String promptText(String label, String defaultValue) throws IOException {
        Objects.requireNonNull(label, "label cannot be null");
        out.print(defaultValue != null ? label + " [" + defaultValue + "]: " : label + ": ");
        out.flush();
        String line = in.readLine();
        if (line == null || line.isBlank()) {
            return defaultValue == null ? "" : defaultValue;
        }
        return line.trim();
    }

    public boolean promptConfirm(String label, boolean defaultYes) throws IOException {
        Objects.requireNonNull(label, "label cannot be null");
        out.print(label + (defaultYes ? " [Y/n]: " : " [y/N]: "));
        out.flush();
        String line = in.readLine();
        if (line == null || line.isBlank()) {
            return defaultYes;
        }
        String norm = line.trim().toLowerCase(Locale.ROOT);
        if ("y".equals(norm) || "yes".equals(norm)) return true;
        if ("n".equals(norm) || "no".equals(norm)) return false;
        return defaultYes;
    }

    public String promptChoice(String label, List<String> options) throws IOException {
        Objects.requireNonNull(label, "label cannot be null");
        Objects.requireNonNull(options, "options cannot be null");
        if (options.isEmpty()) {
            throw new IllegalArgumentException("options cannot be empty");
        }
        out.println(label);
        for (int i = 0; i < options.size(); i++) {
            out.println("  " + (i + 1) + ") " + options.get(i));
        }
        out.print("Select [1-" + options.size() + "]: ");
        out.flush();
        String line = in.readLine();
        if (line == null || line.isBlank()) {
            return options.get(0);
        }
        int idx = Integer.parseInt(line.trim()) - 1;
        if (idx < 0 || idx >= options.size()) {
            throw new IllegalArgumentException("Selection out of range: " + line);
        }
        return options.get(idx);
    }

    public static String maskSecret(String secret, char maskChar) {
        if (secret == null || secret.isEmpty()) {
            return "";
        }
        return String.valueOf(maskChar).repeat(secret.length());
    }
}
