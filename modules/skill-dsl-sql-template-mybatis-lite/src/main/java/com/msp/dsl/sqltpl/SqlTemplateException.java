package com.msp.dsl.sqltpl;

/**
 * Thrown when a dynamic SQL template cannot be parsed or bound.
 */
public class SqlTemplateException extends RuntimeException {

    public SqlTemplateException(String message) {
        super(message);
    }

    public SqlTemplateException(String message, Throwable cause) {
        super(message, cause);
    }
}
