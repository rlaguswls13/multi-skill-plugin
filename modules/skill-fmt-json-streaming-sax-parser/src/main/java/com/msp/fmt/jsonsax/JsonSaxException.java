package com.msp.fmt.jsonsax;

/**
 * Thrown when malformed JSON is encountered during streaming SAX/pull parsing.
 */
public final class JsonSaxException extends RuntimeException {

    private final long line;
    private final long column;

    public JsonSaxException(String message, long line, long column) {
        super(message + " (line " + line + ", col " + column + ")");
        this.line = line;
        this.column = column;
    }

    public long line() {
        return line;
    }

    public long column() {
        return column;
    }
}
