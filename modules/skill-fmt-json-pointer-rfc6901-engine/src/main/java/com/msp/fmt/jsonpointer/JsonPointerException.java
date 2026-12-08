package com.msp.fmt.jsonpointer;

/**
 * Thrown when an RFC 6901 JSON Pointer expression is malformed or cannot be applied to a target document.
 */
public final class JsonPointerException extends RuntimeException {

    public JsonPointerException(String message) {
        super(message);
    }
}
