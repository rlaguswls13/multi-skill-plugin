package com.msp.msg.dagworkflow;

import com.msp.msg.dagworkflow.WorkflowResults.TaskResult;
import com.msp.msg.dagworkflow.WorkflowResults.TaskStatus;
import com.msp.msg.dagworkflow.WorkflowResults.WorkflowResult;

import java.time.Duration;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.function.Function;

/**
 * Dependency DAG workflow executor with:
 * <ul>
 *   <li>Kahn's topological sort and compile-time cycle detection</li>
 *   <li>Level-by-level parallel execution on Java 21 Virtual Threads</li>
 *   <li>Automatic downstream failure propagation ({@link TaskStatus#SKIPPED})</li>
 * </ul>
 */
public final class DagWorkflow {

    private record TaskNode(String id, Function<WorkflowContext, Object> action, Set<String> dependencies) {
    }

    private final Map<String, TaskNode> nodes;
    private final List<List<String>> executionLevels;

    private DagWorkflow(Map<String, TaskNode> nodes, List<List<String>> executionLevels) {
        this.nodes = nodes;
        this.executionLevels = executionLevels;
    }

    public static Builder builder() {
        return new Builder();
    }

    /**
     * Returns the precomputed topological execution levels (tasks in the same level run in parallel).
     */
    public List<List<String>> executionLevels() {
        return executionLevels;
    }

    public WorkflowResult execute() {
        return execute(new WorkflowContext());
    }

    /**
     * Executes the DAG workflow level-by-level using Java 21 Virtual Threads.
     * Any task whose dependency failed or was skipped is automatically marked {@link TaskStatus#SKIPPED}.
     */
    public WorkflowResult execute(WorkflowContext context) {
        Objects.requireNonNull(context, "context must not be null");
        long workflowStart = System.nanoTime();
        Map<String, TaskResult> results = new ConcurrentHashMap<>();

        try (ExecutorService executor = Executors.newVirtualThreadPerTaskExecutor()) {
            for (List<String> level : executionLevels) {
                List<CompletableFuture<Void>> futures = new ArrayList<>(level.size());
                for (String taskId : level) {
                    TaskNode node = nodes.get(taskId);
                    boolean anyDependencyFailed = node.dependencies().stream()
                            .anyMatch(dep -> {
                                TaskResult depRes = results.get(dep);
                                return depRes == null || depRes.status() != TaskStatus.SUCCEEDED;
                            });

                    if (anyDependencyFailed) {
                        results.put(taskId, new TaskResult(taskId, TaskStatus.SKIPPED, null, null, Duration.ZERO));
                        continue;
                    }

                    CompletableFuture<Void> cf = CompletableFuture.runAsync(() -> {
                        long start = System.nanoTime();
                        try {
                            Object output = node.action().apply(context);
                            if (output != null) {
                                context.put(taskId, output);
                            }
                            Duration dur = Duration.ofNanos(System.nanoTime() - start);
                            results.put(taskId, new TaskResult(taskId, TaskStatus.SUCCEEDED, output, null, dur));
                        } catch (Throwable t) {
                            Duration dur = Duration.ofNanos(System.nanoTime() - start);
                            results.put(taskId, new TaskResult(taskId, TaskStatus.FAILED, null, t, dur));
                        }
                    }, executor);
                    futures.add(cf);
                }
                CompletableFuture.allOf(futures.toArray(CompletableFuture[]::new)).join();
            }
        }

        Map<String, TaskResult> orderedResults = new LinkedHashMap<>();
        boolean allSucceeded = true;
        for (String id : nodes.keySet()) {
            TaskResult tr = results.get(id);
            orderedResults.put(id, tr);
            if (tr == null || tr.status() != TaskStatus.SUCCEEDED) {
                allSucceeded = false;
            }
        }

        Duration total = Duration.ofNanos(System.nanoTime() - workflowStart);
        return new WorkflowResult(
                allSucceeded,
                executionLevels,
                Collections.unmodifiableMap(orderedResults),
                total
        );
    }

    public static final class Builder {
        private final Map<String, TaskNode> nodes = new LinkedHashMap<>();

        private Builder() {
        }

        public Builder task(String id, Runnable action, String... dependencies) {
            Objects.requireNonNull(action, "action must not be null");
            return task(id, ctx -> {
                action.run();
                return null;
            }, dependencies);
        }

        public Builder task(String id, Function<WorkflowContext, Object> action, String... dependencies) {
            if (id == null || id.isBlank()) {
                throw new IllegalArgumentException("Task id must not be null or blank");
            }
            Objects.requireNonNull(action, "action must not be null");
            if (nodes.containsKey(id)) {
                throw new IllegalArgumentException("Duplicate task id: '" + id + "'");
            }
            Set<String> deps = new LinkedHashSet<>();
            if (dependencies != null) {
                for (String dep : dependencies) {
                    if (dep == null || dep.isBlank()) {
                        throw new IllegalArgumentException("Dependency id for task '" + id + "' must not be blank");
                    }
                    deps.add(dep);
                }
            }
            nodes.put(id, new TaskNode(id, action, Collections.unmodifiableSet(deps)));
            return this;
        }

        public DagWorkflow build() {
            // 1. Validate all declared dependencies exist
            for (TaskNode node : nodes.values()) {
                for (String dep : node.dependencies()) {
                    if (!nodes.containsKey(dep)) {
                        throw new IllegalArgumentException(
                                "Task '" + node.id() + "' depends on unknown task '" + dep + "'");
                    }
                }
            }

            // 2. Kahn's topological level-by-level sort & cycle detection
            Map<String, Integer> inDegree = new LinkedHashMap<>();
            Map<String, List<String>> dependents = new LinkedHashMap<>();
            for (TaskNode node : nodes.values()) {
                inDegree.put(node.id(), node.dependencies().size());
                dependents.put(node.id(), new ArrayList<>());
            }
            for (TaskNode node : nodes.values()) {
                for (String dep : node.dependencies()) {
                    dependents.get(dep).add(node.id());
                }
            }

            List<List<String>> levels = new ArrayList<>();
            List<String> ready = new ArrayList<>();
            for (Map.Entry<String, Integer> e : inDegree.entrySet()) {
                if (e.getValue() == 0) {
                    ready.add(e.getKey());
                }
            }

            int visited = 0;
            while (!ready.isEmpty()) {
                levels.add(List.copyOf(ready));
                visited += ready.size();
                List<String> nextReady = new ArrayList<>();
                for (String completed : ready) {
                    for (String child : dependents.get(completed)) {
                        int remaining = inDegree.get(child) - 1;
                        inDegree.put(child, remaining);
                        if (remaining == 0) {
                            nextReady.add(child);
                        }
                    }
                }
                ready = nextReady;
            }

            if (visited != nodes.size()) {
                List<String> cycleNodes = inDegree.entrySet().stream()
                        .filter(e -> e.getValue() > 0)
                        .map(Map.Entry::getKey)
                        .toList();
                throw new IllegalStateException("Cycle detected in DAG workflow involving tasks: " + cycleNodes);
            }

            return new DagWorkflow(Collections.unmodifiableMap(new LinkedHashMap<>(nodes)), List.copyOf(levels));
        }
    }
}
