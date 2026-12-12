package com.msp.msg.commandbus;

/**
 * Thrown by validation middleware when a command fails validation rules.
 */
public class CommandValidationException extends RuntimeException {

    public CommandValidationException(String message) {
        super(message);
    }
}
