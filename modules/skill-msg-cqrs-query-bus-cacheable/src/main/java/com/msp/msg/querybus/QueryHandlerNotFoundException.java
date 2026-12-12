package com.msp.msg.querybus;

/**
 * Thrown when no {@link QueryHandler} is registered for a dispatched query class.
 */
public class QueryHandlerNotFoundException extends RuntimeException {

    private final Class<?> queryType;

    public QueryHandlerNotFoundException(Class<?> queryType) {
        super("No QueryHandler registered for query type: " + queryType.getName());
        this.queryType = queryType;
    }

    public Class<?> queryType() {
        return queryType;
    }
}
