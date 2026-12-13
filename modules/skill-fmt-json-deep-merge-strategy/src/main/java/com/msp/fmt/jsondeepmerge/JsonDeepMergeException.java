package com.msp.fmt.jsondeepmerge;

/**
 * Thrown when JSON parsing or serialization fails during deep merge operations.
 */
public final class JsonDeepMergeException extends RuntimeException {

    public JsonDeepMergeException(String message) {
        super(message);
    }

    public JsonDeepMergeException(String message, Throwable cause) {
        super(message, cause);
    }
}
