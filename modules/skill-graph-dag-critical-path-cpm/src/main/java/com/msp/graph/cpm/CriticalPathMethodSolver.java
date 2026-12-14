package com.msp.graph.cpm;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * Critical Path Method (CPM) project scheduling solver over task DAG computing ES/EF/LS/LF, slack, and makespan (Pure Java 21).
 */
public final class CriticalPathMethodSolver {

    public record TaskSpec(String id, long duration, List<String> dependencies) {
        public TaskSpec {
            Objects.requireNonNull(id, "id");
            if (duration < 0) throw new IllegalArgumentException("duration must be >= 0");
            dependencies = dependencies == null ? List.of() : List.copyOf(dependencies);
        }
    }

    public record TaskSchedule(String id, long duration, long earliestStart, long earliestFinish,
                               long latestStart, long latestFinish, long slack, boolean critical) {
    }

    public record CpmResult(long makespan, List<String> criticalTasks, Map<String, TaskSchedule> schedules) {
    }

    private CriticalPathMethodSolver() {
    }

    public static CpmResult solve(List<TaskSpec> tasks) {
        Objects.requireNonNull(tasks, "tasks");
        Map<String, TaskSpec> byId = new LinkedHashMap<>();
        Map<String, List<String>> successors = new LinkedHashMap<>();
        Map<String, Integer> inDegree = new LinkedHashMap<>();

        for (TaskSpec t : tasks) {
            byId.put(t.id(), t);
            successors.put(t.id(), new ArrayList<>());
            inDegree.put(t.id(), 0);
        }
        for (TaskSpec t : tasks) {
            for (String dep : t.dependencies()) {
                if (!byId.containsKey(dep)) throw new IllegalArgumentException("Unknown dependency: " + dep);
                successors.get(dep).add(t.id());
                inDegree.merge(t.id(), 1, Integer::sum);
            }
        }

        // Kahn topological order
        Deque<String> q = new ArrayDeque<>();
        for (Map.Entry<String, Integer> e : inDegree.entrySet()) {
            if (e.getValue() == 0) q.add(e.getKey());
        }
        List<String> topo = new ArrayList<>();
        while (!q.isEmpty()) {
            String u = q.poll();
            topo.add(u);
            for (String v : successors.get(u)) {
                int rem = inDegree.merge(v, -1, Integer::sum);
                if (rem == 0) q.add(v);
            }
        }
        if (topo.size() != tasks.size()) {
            throw new IllegalArgumentException("Cycle detected in task DAG");
        }

        // Forward pass
        Map<String, Long> es = new LinkedHashMap<>();
        Map<String, Long> ef = new LinkedHashMap<>();
        long makespan = 0;
        for (String id : topo) {
            long start = 0;
            for (String dep : byId.get(id).dependencies()) {
                start = Math.max(start, ef.get(dep));
            }
            long finish = start + byId.get(id).duration();
            es.put(id, start);
            ef.put(id, finish);
            makespan = Math.max(makespan, finish);
        }

        // Backward pass
        Map<String, Long> ls = new LinkedHashMap<>();
        Map<String, Long> lf = new LinkedHashMap<>();
        for (int i = topo.size() - 1; i >= 0; i--) {
            String id = topo.get(i);
            long latestFinish = makespan;
            for (String succ : successors.get(id)) {
                latestFinish = Math.min(latestFinish, ls.get(succ));
            }
            long latestStart = latestFinish - byId.get(id).duration();
            lf.put(id, latestFinish);
            ls.put(id, latestStart);
        }

        Map<String, TaskSchedule> schedules = new LinkedHashMap<>();
        List<String> critical = new ArrayList<>();
        for (String id : topo) {
            long slack = ls.get(id) - es.get(id);
            boolean isCrit = slack == 0;
            if (isCrit) critical.add(id);
            schedules.put(id, new TaskSchedule(id, byId.get(id).duration(),
                    es.get(id), ef.get(id), ls.get(id), lf.get(id), slack, isCrit));
        }
        return new CpmResult(makespan, List.copyOf(critical), Map.copyOf(schedules));
    }
}
