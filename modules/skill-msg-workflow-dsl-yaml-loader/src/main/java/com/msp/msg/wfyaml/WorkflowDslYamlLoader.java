package com.msp.msg.wfyaml;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * Pure Java 21 lightweight YAML workflow DSL loader with dependency validation and topological ordering.
 */
public final class WorkflowDslYamlLoader {

    public record StepDef(String id, String action, List<String> needs) {
        public StepDef {
            Objects.requireNonNull(id, "id must not be null");
            Objects.requireNonNull(action, "action must not be null");
            needs = List.copyOf(needs);
        }
    }

    public record WorkflowDef(String name, List<StepDef> steps) {
        public WorkflowDef {
            Objects.requireNonNull(name, "name must not be null");
            steps = List.copyOf(steps);
        }

        public List<String> executionOrder() {
            Map<String, StepDef> byId = new LinkedHashMap<>();
            Map<String, Integer> indeg = new LinkedHashMap<>();
            Map<String, List<String>> adj = new LinkedHashMap<>();
            for (StepDef s : steps) {
                if (byId.put(s.id(), s) != null) {
                    throw new IllegalArgumentException("Duplicate step id: " + s.id());
                }
                indeg.put(s.id(), 0);
                adj.put(s.id(), new ArrayList<>());
            }
            for (StepDef s : steps) {
                for (String dep : s.needs()) {
                    if (!byId.containsKey(dep)) {
                        throw new IllegalArgumentException("Unknown dependency '" + dep + "' in step '" + s.id() + "'");
                    }
                    adj.get(dep).add(s.id());
                    indeg.put(s.id(), indeg.get(s.id()) + 1);
                }
            }
            Deque<String> q = new ArrayDeque<>();
            for (var e : indeg.entrySet()) {
                if (e.getValue() == 0) q.add(e.getKey());
            }
            List<String> order = new ArrayList<>();
            while (!q.isEmpty()) {
                String cur = q.poll();
                order.add(cur);
                for (String next : adj.get(cur)) {
                    int rem = indeg.get(next) - 1;
                    indeg.put(next, rem);
                    if (rem == 0) q.add(next);
                }
            }
            if (order.size() != steps.size()) {
                throw new IllegalArgumentException("Cycle detected in workflow DAG");
            }
            return List.copyOf(order);
        }
    }

    private WorkflowDslYamlLoader() {
    }

    public static WorkflowDef parse(String yaml) {
        Objects.requireNonNull(yaml, "yaml must not be null");
        String name = "unnamed";
        List<StepDef> steps = new ArrayList<>();
        String curId = null;
        String curAction = "";
        List<String> curNeeds = new ArrayList<>();

        for (String raw : yaml.split("\\R")) {
            String line = raw.trim();
            if (line.isEmpty() || line.startsWith("#") || line.equals("steps:")) {
                continue;
            }
            if (line.startsWith("name:") && curId == null) {
                name = unquote(line.substring(5).trim());
            } else if (line.startsWith("- id:")) {
                if (curId != null) {
                    steps.add(new StepDef(curId, curAction, curNeeds));
                }
                curId = unquote(line.substring(5).trim());
                curAction = "";
                curNeeds = new ArrayList<>();
            } else if (line.startsWith("action:")) {
                curAction = unquote(line.substring(7).trim());
            } else if (line.startsWith("needs:")) {
                String rhs = line.substring(6).trim();
                if (rhs.startsWith("[") && rhs.endsWith("]")) {
                    String inner = rhs.substring(1, rhs.length() - 1).trim();
                    if (!inner.isEmpty()) {
                        for (String part : inner.split(",")) {
                            curNeeds.add(unquote(part.trim()));
                        }
                    }
                }
            }
        }
        if (curId != null) {
            steps.add(new StepDef(curId, curAction, curNeeds));
        }
        return new WorkflowDef(name, steps);
    }

    private static String unquote(String s) {
        if ((s.startsWith("\"") && s.endsWith("\"")) || (s.startsWith("'") && s.endsWith("'"))) {
            return s.length() >= 2 ? s.substring(1, s.length() - 1) : s;
        }
        return s;
    }
}
