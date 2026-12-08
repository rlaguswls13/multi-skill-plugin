package com.msp.test.chaosmonkey;

/**
 * Strategy interface for sleeping during chaos latency injection.
 * Defaults to {@link Thread#sleep(long)}, and can be replaced in unit tests for instant verification.
 */
@FunctionalInterface
public interface LatencySleeper {
    void sleepMillis(long millis) throws InterruptedException;
}
