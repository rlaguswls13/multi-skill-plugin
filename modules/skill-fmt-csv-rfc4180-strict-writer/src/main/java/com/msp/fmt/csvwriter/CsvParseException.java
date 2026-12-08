package com.msp.fmt.csvwriter;

/**
 * Thrown when CSV input violates RFC 4180 quoting or structure rules.
 */
public final class CsvParseException extends RuntimeException {

    public CsvParseException(String message) {
        super(message);
    }
}
