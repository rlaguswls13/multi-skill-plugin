package com.msp.test.shadowcmp;

import java.util.Objects;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.Executor;
import java.util.concurrent.atomic.AtomicLong;
import java.util.function.BiPredicate;
import java.util.function.Function;

/**
 * Compares primary (prod) and shadow (candidate) executions asynchronously while isolating
 * candidate errors and tracking match/mismatch/error counters.
 */
public final class ShadowTrafficComparator<Req, Res> {

    public record ComparisonOutcome<Res>(
            Res primaryResult,
            Res candidateResult,
            boolean matched,
            Throwable candidateError) {}

    public record Stats(long total, long matched, long mismatched, long candidateErrors) {
        public double matchRate() {
            return total == 0 ? 1.0 : (double) matched / total;
        }
    }

    private final Function<Req, Res> primary;
    private final Function<Req, Res> candidate;
    private final BiPredicate<Res, Res> equality;
    private final Executor executor;

    private final AtomicLong total = new AtomicLong();
    private final AtomicLong matched = new AtomicLong();
    private final AtomicLong mismatched = new AtomicLong();
    private final AtomicLong candidateErrors = new AtomicLong();

    public ShadowTrafficComparator(
            Function<Req, Res> primary,
            Function<Req, Res> candidate,
            BiPredicate<Res, Res> equality,
            Executor executor) {
        this.primary = Objects.requireNonNull(primary, "primary must not be null");
        this.candidate = Objects.requireNonNull(candidate, "candidate must not be null");
        this.equality = Objects.requireNonNull(equality, "equality must not be null");
        this.executor = Objects.requireNonNull(executor, "executor must not be null");
    }

    public CompletableFuture<ComparisonOutcome<Res>> executeAndCompare(Req request) {
        Res prod = primary.apply(request);
        return CompletableFuture.supplyAsync(() -> {
            total.incrementAndGet();
            try {
                Res cand = candidate.apply(request);
                boolean eq = equality.test(prod, cand);
                if (eq) {
                    matched.incrementAndGet();
                } else {
                    mismatched.incrementAndGet();
                }
                return new ComparisonOutcome<>(prod, cand, eq, null);
            } catch (Throwable t) {
                candidateErrors.incrementAndGet();
                return new ComparisonOutcome<>(prod, null, false, t);
            }
        }, executor);
    }

    public Stats stats() {
        return new Stats(total.get(), matched.get(), mismatched.get(), candidateErrors.get());
    }
}
