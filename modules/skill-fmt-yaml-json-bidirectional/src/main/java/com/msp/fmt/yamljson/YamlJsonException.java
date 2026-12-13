package com.msp.fmt.yamljson;

/**
 * Thrown when YAML or JSON parsing or conversion fails.
 */
public final class YamlJsonException extends RuntimeException {

    public YamlJsonException(String message) {
        super(message);
    }

    public YamlJsonException(String message, Throwable cause) {
        super(message, cause);
    }
}
