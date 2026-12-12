package com.msp.msg.commandbus;

/**
 * Thrown when no {@link CommandHandler} is registered for a dispatched command class.
 */
public class CommandHandlerNotFoundException extends RuntimeException {

    private final Class<?> commandType;

    public CommandHandlerNotFoundException(Class<?> commandType) {
        super("No CommandHandler registered for command type: " + commandType.getName());
        this.commandType = commandType;
    }

    public Class<?> commandType() {
        return commandType;
    }
}
