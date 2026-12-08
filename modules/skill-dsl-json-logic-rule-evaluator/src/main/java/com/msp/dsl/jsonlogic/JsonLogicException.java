package com.msp.dsl.jsonlogic;

/**
 * Exception thrown when evaluating an invalid JsonLogic rule or encountering an illegal operation.
 */
public class JsonLogicException extends RuntimeException {

    public JsonLogicException(String message) {
        super(message);
    }
}
