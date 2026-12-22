package com.msp.conc.epochreclaim;

import java.util.Iterator;
import java.util.Objects;
import java.util.Queue;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicLong;

/**
 * Epoch-based safe memory/resource reclamation (EBR-Lite). Readers pin the current global epoch
 * via {@link #enter()}; retired resources are only reclaimed once no active reader holds an epoch
 * less than or equal to the retirement epoch.
 */
public final class EpochReclaimerLite {

    private record RetiredItem(long retiredAtEpoch, Runnable reclaimAction) {}

    public final class Guard implements AutoCloseable {
        private final long guardId;
        private final long pinnedEpoch;
        private final AtomicBoolean closed = new AtomicBoolean(false);

        private Guard(long guardId, long pinnedEpoch) {
            this.guardId = guardId;
            this.pinnedEpoch = pinnedEpoch;
        }

        public long pinnedEpoch() {
            return pinnedEpoch;
        }

        @Override
        public void close() {
            if (closed.compareAndSet(false, true)) {
                activeGuards.remove(guardId);
            }
        }
    }

    private final AtomicLong globalEpoch = new AtomicLong(1L);
    private final AtomicLong guardIdSeq = new AtomicLong(0L);
    private final ConcurrentHashMap<Long, Long> activeGuards = new ConcurrentHashMap<>();
    private final Queue<RetiredItem> retiredQueue = new ConcurrentLinkedQueue<>();

    public Guard enter() {
        long id = guardIdSeq.incrementAndGet();
        long epoch = globalEpoch.get();
        activeGuards.put(id, epoch);
        return new Guard(id, epoch);
    }

    public void retire(Runnable reclaimAction) {
        Objects.requireNonNull(reclaimAction, "reclaimAction cannot be null");
        retiredQueue.add(new RetiredItem(globalEpoch.get(), reclaimAction));
    }

    public int advanceAndReclaim() {
        long newEpoch = globalEpoch.incrementAndGet();
        long minActiveEpoch = activeGuards.values().stream()
                .mapToLong(Long::longValue)
                .min()
                .orElse(newEpoch);

        int reclaimed = 0;
        Iterator<RetiredItem> it = retiredQueue.iterator();
        while (it.hasNext()) {
            RetiredItem item = it.next();
            if (item.retiredAtEpoch() < minActiveEpoch) {
                it.remove();
                item.reclaimAction().run();
                reclaimed++;
            }
        }
        return reclaimed;
    }

    public long currentEpoch() {
        return globalEpoch.get();
    }

    public int pendingCount() {
        return retiredQueue.size();
    }

    public int activeReaderCount() {
        return activeGuards.size();
    }
}
