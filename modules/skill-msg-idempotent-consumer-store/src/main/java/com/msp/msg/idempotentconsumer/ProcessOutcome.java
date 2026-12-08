package com.msp.msg.idempotentconsumer;

/**
 * Outcome of {@link IdempotentConsumerStore#tryCompute(String, java.util.function.Supplier)}.
 */
public record ProcessOutcome<T>(boolean executed, boolean duplicate, T result) {
    public static <T> ProcessOutcome<T> executed(T result) {
        return new ProcessOutcome<>(true, false, result);
    }

    public static <T> ProcessOutcome<T> duplicateOutcome() {
        return new ProcessOutcome<>(false, true, null);
    }
}
