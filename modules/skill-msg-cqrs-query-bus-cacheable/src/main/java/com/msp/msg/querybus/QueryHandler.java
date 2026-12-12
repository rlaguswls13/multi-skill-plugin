package com.msp.msg.querybus;

/**
 * Handler responsible for executing a single typed {@link Query}.
 *
 * @param <Q> query type
 * @param <R> result type
 */
@FunctionalInterface
public interface QueryHandler<Q extends Query<R>, R> {
    R handle(Q query);
}
