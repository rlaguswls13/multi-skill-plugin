package com.msp.fmt.json5;

/**
 * Thrown when a JSON5 / JSONC input cannot be parsed due to syntax errors or unsupported constructs.
 */
public final class Json5ParseException extends RuntimeException {

    private final int line;
    private final int column;

    public Json5ParseException(String message, int line, int column) {
        super(message + " (line " + line + ", col " + column + ")");
        this.line = line;
        this.column = column;
    }

    public int line() {
        return line;
    }

    public int column() {
        return column;
    }
}
