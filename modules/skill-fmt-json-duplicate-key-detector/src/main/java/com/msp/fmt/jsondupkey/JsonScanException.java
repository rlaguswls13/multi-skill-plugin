package com.msp.fmt.jsondupkey;

/**
 * Thrown when the input JSON is syntactically malformed during duplicate key scanning.
 */
public final class JsonScanException extends RuntimeException {

    private final int line;
    private final int column;

    public JsonScanException(String message, int line, int column) {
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
