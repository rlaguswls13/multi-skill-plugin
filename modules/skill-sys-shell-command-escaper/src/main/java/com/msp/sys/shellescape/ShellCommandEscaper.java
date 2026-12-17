package com.msp.sys.shellescape;

import java.util.List;
import java.util.Objects;
import java.util.stream.Collectors;

/**
 * Pure Java shell argument escaper for POSIX {@code sh}/{@code bash}, PowerShell, and Windows {@code cmd.exe}.
 */
public final class ShellCommandEscaper {

    public enum ShellDialect { POSIX_SH, POWERSHELL, WINDOWS_CMD }

    private ShellCommandEscaper() {
    }

    public static String escapeArg(String arg, ShellDialect dialect) {
        Objects.requireNonNull(arg, "arg");
        Objects.requireNonNull(dialect, "dialect");
        if (arg.indexOf('\0') >= 0) {
            throw new IllegalArgumentException("Shell arguments must not contain NUL bytes");
        }
        return switch (dialect) {
            case POSIX_SH -> escapePosix(arg);
            case POWERSHELL -> escapePowerShell(arg);
            case WINDOWS_CMD -> escapeWindowsCmd(arg);
        };
    }

    public static String joinCommand(List<String> argv, ShellDialect dialect) {
        Objects.requireNonNull(argv, "argv");
        return argv.stream().map(a -> escapeArg(a, dialect)).collect(Collectors.joining(" "));
    }

    private static String escapePosix(String arg) {
        if (arg.isEmpty()) return "''";
        if (arg.matches("[a-zA-Z0-9_./:@%+=,-]+")) return arg;
        return "'" + arg.replace("'", "'\"'\"'") + "'";
    }

    private static String escapePowerShell(String arg) {
        if (arg.isEmpty()) return "''";
        if (arg.matches("[a-zA-Z0-9_./:-]+")) return arg;
        return "'" + arg.replace("'", "''") + "'";
    }

    private static String escapeWindowsCmd(String arg) {
        if (arg.isEmpty()) return "\"\"";
        StringBuilder sb = new StringBuilder("\"");
        for (int i = 0; i < arg.length(); i++) {
            char c = arg.charAt(i);
            if (c == '"') sb.append("\\\"");
            else if (c == '%') sb.append("%%");
            else sb.append(c);
        }
        sb.append('"');
        return sb.toString();
    }
}
