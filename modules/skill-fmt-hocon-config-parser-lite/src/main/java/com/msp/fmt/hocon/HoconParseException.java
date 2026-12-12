package com.msp.fmt.hocon;

/**
 * Thrown when a HOCON-lite configuration cannot be parsed or contains an unresolvable/cyclic substitution.
 */
public final class HoconParseException extends RuntimeException {

    private final int line;
    private final int column;

    public HoconParseException(String message, int line, int column) {
        super(message + " (line " + line + ", col " + column + ")");
        this.line = line;
        this.column = column;
    }

    public HoconParseException(String message) {
        super(message);
        this.line = -1;
        this.column = -1;
    }

    public int line() {
        return line;
    }

    public int column() {
        return column;
    }
}
