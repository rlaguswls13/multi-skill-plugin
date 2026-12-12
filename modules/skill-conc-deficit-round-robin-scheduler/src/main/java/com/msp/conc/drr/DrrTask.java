package com.msp.conc.drr;

/**
 * Task dispatched by {@link DeficitRoundRobinScheduler}.
 *
 * @param flowId  flow identifier
 * @param payload task payload
 * @param cost    positive integer cost (e.g., payload bytes, compute units, token count)
 * @param <T>     payload type
 */
public record DrrTask<T>(
        String flowId,
        T payload,
        long cost
) {
}
