package com.msp.fmt.toml;

/**
 * Thrown when TOML input violates TOML v1.0.0 syntax or semantic rules.
 */
public final class TomlParseException extends RuntimeException {

    private final int line;

    public TomlParseException(String message, int line) {
        super("TOML parse error at line " + line + ": " + message);
        this.line = line;
    }

    public TomlParseException(String message, int line, Throwable cause) {
        super("TOML parse error at line " + line + ": " + message, cause);
        this.line = line;
    }

    public int line() {
        return line;
    }
}
