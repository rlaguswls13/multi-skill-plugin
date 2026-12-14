package com.msp.cloud.darklaunch;

import java.util.Objects;
import java.util.concurrent.atomic.AtomicLong;
import java.util.function.BiPredicate;
import java.util.function.Function;

/**
 * Deterministic dark-launch / shadow-traffic mirroring gate isolating shadow errors from primary responses (Pure Java 21).
 */
public final class DarkLaunchMirrorGate<Req, Resp> {

    public record MirrorStats(long totalRequests, long mirroredCount, long shadowErrors, long responseMismatches) {
    }

    private final int mirrorPercent;
    private final Function<Req, Resp> primary;
    private final Function<Req, Resp> shadow;
    private final BiPredicate<Resp, Resp> responseComparator;

    private final AtomicLong total = new AtomicLong();
    private final AtomicLong mirrored = new AtomicLong();
    private final AtomicLong shadowErrors = new AtomicLong();
    private final AtomicLong mismatches = new AtomicLong();

    public DarkLaunchMirrorGate(int mirrorPercent, Function<Req, Resp> primary,
                                Function<Req, Resp> shadow, BiPredicate<Resp, Resp> responseComparator) {
        if (mirrorPercent < 0 || mirrorPercent > 100) {
            throw new IllegalArgumentException("mirrorPercent must be 0..100");
        }
        this.mirrorPercent = mirrorPercent;
        this.primary = Objects.requireNonNull(primary, "primary");
        this.shadow = Objects.requireNonNull(shadow, "shadow");
        this.responseComparator = Objects.requireNonNull(responseComparator, "responseComparator");
    }

    public Resp execute(String routingKey, Req request) {
        Objects.requireNonNull(routingKey, "routingKey");
        total.incrementAndGet();
        Resp primaryResp = primary.apply(request);
        if (shouldMirror(routingKey)) {
            mirrored.incrementAndGet();
            try {
                Resp shadowResp = shadow.apply(request);
                if (!responseComparator.test(primaryResp, shadowResp)) {
                    mismatches.incrementAndGet();
                }
            } catch (RuntimeException ignored) {
                shadowErrors.incrementAndGet();
            }
        }
        return primaryResp;
    }

    public boolean shouldMirror(String routingKey) {
        if (mirrorPercent == 0) return false;
        if (mirrorPercent == 100) return true;
        int bucket = Math.floorMod(routingKey.hashCode(), 100);
        return bucket < mirrorPercent;
    }

    public MirrorStats stats() {
        return new MirrorStats(total.get(), mirrored.get(), shadowErrors.get(), mismatches.get());
    }
}
