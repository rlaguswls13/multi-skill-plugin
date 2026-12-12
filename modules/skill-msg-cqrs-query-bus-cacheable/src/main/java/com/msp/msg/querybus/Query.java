package com.msp.msg.querybus;

/**
 * Marker interface for a CQRS read query returning a result of type {@code R}.
 *
 * <p>Implementations used with TTL caching should implement value-based {@code equals}
 * and {@code hashCode} (Java {@code record} types provide this automatically).
 *
 * @param <R> result type returned by the query handler
 */
public interface Query<R> {
}
