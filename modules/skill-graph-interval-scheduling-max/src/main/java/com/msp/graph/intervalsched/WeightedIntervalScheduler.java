package com.msp.graph.intervalsched;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;

/**
 * Solves Weighted Interval Scheduling in O(N log N) using finish-time sorting,
 * binary search for compatible predecessors, and dynamic programming reconstruction.
 */
public final class WeightedIntervalScheduler {

    public record Job(String id, long start, long end, double weight) {
        public Job {
            Objects.requireNonNull(id, "id");
            if (end < start) throw new IllegalArgumentException("end must be >= start");
            if (weight < 0) throw new IllegalArgumentException("weight must be non-negative");
        }
    }

    public record ScheduleResult(List<Job> selectedJobs, double totalWeight) {
        public ScheduleResult { selectedJobs = List.copyOf(selectedJobs); }
    }

    private WeightedIntervalScheduler() {}

    public static ScheduleResult optimize(List<Job> jobs) {
        Objects.requireNonNull(jobs, "jobs");
        if (jobs.isEmpty()) return new ScheduleResult(List.of(), 0.0);

        List<Job> sorted = new ArrayList<>(jobs);
        sorted.sort(Comparator.comparingLong(Job::end).thenComparingLong(Job::start));
        int n = sorted.size();

        int[] prev = new int[n];
        for (int i = 0; i < n; i++) {
            prev[i] = findLastNonOverlapping(sorted, i);
        }

        double[] dp = new double[n + 1];
        boolean[] take = new boolean[n];
        for (int i = 1; i <= n; i++) {
            Job job = sorted.get(i - 1);
            double incl = job.weight() + (prev[i - 1] >= 0 ? dp[prev[i - 1] + 1] : 0.0);
            double excl = dp[i - 1];
            if (incl > excl) {
                dp[i] = incl;
                take[i - 1] = true;
            } else {
                dp[i] = excl;
            }
        }

        List<Job> chosen = new ArrayList<>();
        int idx = n - 1;
        while (idx >= 0) {
            if (take[idx]) {
                chosen.add(sorted.get(idx));
                idx = prev[idx];
            } else {
                idx--;
            }
        }
        Collections.reverse(chosen);
        return new ScheduleResult(chosen, dp[n]);
    }

    private static int findLastNonOverlapping(List<Job> sorted, int i) {
        long start = sorted.get(i).start();
        int lo = 0, hi = i - 1, ans = -1;
        while (lo <= hi) {
            int mid = (lo + hi) >>> 1;
            if (sorted.get(mid).end() <= start) {
                ans = mid;
                lo = mid + 1;
            } else {
                hi = mid - 1;
            }
        }
        return ans;
    }
}
