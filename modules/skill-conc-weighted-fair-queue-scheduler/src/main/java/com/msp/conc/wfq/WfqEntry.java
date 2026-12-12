package com.msp.conc.wfq;

/**
 * Scheduled entry dispatched by {@link WeightedFairQueueScheduler}.
 *
 * @param flowId            tenant/flow identifier
 * @param payload           task payload
 * @param cost              task cost/size weight
 * @param virtualFinishTime computed WFQ virtual finish time
 * @param <T>               payload type
 */
public record WfqEntry<T>(
        String flowId,
        T payload,
        double cost,
        double virtualFinishTime
) {
}
