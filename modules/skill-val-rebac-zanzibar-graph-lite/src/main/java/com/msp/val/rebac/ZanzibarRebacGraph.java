package com.msp.val.rebac;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.locks.ReentrantReadWriteLock;

/**
 * Google Zanzibar-style Relationship-Based Access Control (ReBAC) tuple graph.
 * <p>
 * Supports direct subject tuples ({@code user:alice}), transitive userset/group expansion
 * ({@code group:eng#member}), wildcard subjects ({@code *} or {@code user:*}),
 * namespace relation implications (e.g., {@code owner -> editor -> viewer}), and
 * cycle/depth protection.
 */
public final class ZanzibarRebacGraph {

    public static final int DEFAULT_MAX_DEPTH = 64;

    private final int maxDepth;
    private final ReentrantReadWriteLock lock = new ReentrantReadWriteLock();
    private final Map<ObjectRelationKey, Set<RelationTuple>> tuplesByKey = new HashMap<>();
    private final Set<RelationTuple> allTuples = new LinkedHashSet<>();
    // namespace -> (targetRelation -> set of higher relations that imply targetRelation)
    private final Map<String, Map<String, Set<String>>> impliedBy = new HashMap<>();

    public ZanzibarRebacGraph() {
        this(DEFAULT_MAX_DEPTH);
    }

    public ZanzibarRebacGraph(int maxDepth) {
        if (maxDepth <= 0) {
            throw new IllegalArgumentException("maxDepth must be positive");
        }
        this.maxDepth = maxDepth;
    }

    public ZanzibarRebacGraph writeTuple(String object, String relation, String subject) {
        return writeTuple(new RelationTuple(object, relation, subject));
    }

    public ZanzibarRebacGraph writeTuple(RelationTuple tuple) {
        if (tuple == null) {
            throw new IllegalArgumentException("tuple must not be null");
        }
        lock.writeLock().lock();
        try {
            ObjectRelationKey key = new ObjectRelationKey(tuple.object(), tuple.relation());
            tuplesByKey.computeIfAbsent(key, k -> new LinkedHashSet<>()).add(tuple);
            allTuples.add(tuple);
            return this;
        } finally {
            lock.writeLock().unlock();
        }
    }

    public boolean deleteTuple(String object, String relation, String subject) {
        RelationTuple tuple = new RelationTuple(object, relation, subject);
        lock.writeLock().lock();
        try {
            boolean removed = allTuples.remove(tuple);
            if (removed) {
                ObjectRelationKey key = new ObjectRelationKey(tuple.object(), tuple.relation());
                Set<RelationTuple> bucket = tuplesByKey.get(key);
                if (bucket != null) {
                    bucket.remove(tuple);
                    if (bucket.isEmpty()) {
                        tuplesByKey.remove(key);
                    }
                }
            }
            return removed;
        } finally {
            lock.writeLock().unlock();
        }
    }

    /**
     * Declares that within {@code objectNamespace}, holding {@code higherRelation}
     * implies {@code impliedRelation} (for example, {@code ("doc", "owner", "editor")}).
     */
    public ZanzibarRebacGraph addImpliedRelation(
            String objectNamespace,
            String higherRelation,
            String impliedRelation) {
        String ns = requireNonBlank(objectNamespace, "objectNamespace");
        String higher = requireNonBlank(higherRelation, "higherRelation");
        String implied = requireNonBlank(impliedRelation, "impliedRelation");
        lock.writeLock().lock();
        try {
            impliedBy.computeIfAbsent(ns, k -> new HashMap<>())
                    .computeIfAbsent(implied, k -> new LinkedHashSet<>())
                    .add(higher);
            return this;
        } finally {
            lock.writeLock().unlock();
        }
    }

    public boolean check(String subject, String relation, String object) {
        return checkWithTrace(subject, relation, object).allowed();
    }

    public CheckResult checkWithTrace(String subject, String relation, String object) {
        String normalizedSubject = requireNonBlank(subject, "subject");
        String normalizedRelation = requireNonBlank(relation, "relation");
        String normalizedObject = requireNonBlank(object, "object");

        lock.readLock().lock();
        try {
            Set<ObjectRelationKey> visited = new HashSet<>();
            List<String> path = new ArrayList<>();
            boolean[] cycleFlag = new boolean[1];
            boolean allowed = dfsCheck(
                    normalizedSubject,
                    normalizedObject,
                    normalizedRelation,
                    0,
                    visited,
                    path,
                    cycleFlag);
            return new CheckResult(allowed, allowed ? path : List.of(), cycleFlag[0]);
        } finally {
            lock.readLock().unlock();
        }
    }

    /**
     * Lists all distinct objects in {@code objectNamespace} for which {@code subject} has {@code relation}.
     */
    public Set<String> listObjects(String subject, String relation, String objectNamespace) {
        String normalizedSubject = requireNonBlank(subject, "subject");
        String normalizedRelation = requireNonBlank(relation, "relation");
        String ns = requireNonBlank(objectNamespace, "objectNamespace");

        lock.readLock().lock();
        try {
            Set<String> candidateObjects = new LinkedHashSet<>();
            for (RelationTuple tuple : allTuples) {
                if (tuple.objectNamespace().equals(ns)) {
                    candidateObjects.add(tuple.object());
                }
            }
            Set<String> allowedObjects = new LinkedHashSet<>();
            for (String obj : candidateObjects) {
                if (check(normalizedSubject, normalizedRelation, obj)) {
                    allowedObjects.add(obj);
                }
            }
            return Collections.unmodifiableSet(allowedObjects);
        } finally {
            lock.readLock().unlock();
        }
    }

    public Set<RelationTuple> listTuples() {
        lock.readLock().lock();
        try {
            return Collections.unmodifiableSet(new LinkedHashSet<>(allTuples));
        } finally {
            lock.readLock().unlock();
        }
    }

    private boolean dfsCheck(
            String targetSubject,
            String object,
            String relation,
            int depth,
            Set<ObjectRelationKey> visited,
            List<String> path,
            boolean[] cycleFlag) {
        if (depth > maxDepth) {
            return false;
        }

        ObjectRelationKey key = new ObjectRelationKey(object, relation);
        if (!visited.add(key)) {
            cycleFlag[0] = true;
            return false;
        }

        try {
            Set<RelationTuple> directTuples = tuplesByKey.getOrDefault(key, Set.of());
            for (RelationTuple tuple : directTuples) {
                if (matchesDirectOrWildcard(tuple.subject(), targetSubject)) {
                    path.add(object + "#" + relation + " -> " + tuple.subject());
                    return true;
                }
            }

            for (RelationTuple tuple : directTuples) {
                if (tuple.isUsersetSubject()) {
                    String step = object + "#" + relation + " -> " + tuple.subject();
                    path.add(step);
                    if (dfsCheck(targetSubject, tuple.usersetObject(), tuple.usersetRelation(),
                            depth + 1, visited, path, cycleFlag)) {
                        return true;
                    }
                    path.remove(path.size() - 1);
                }
            }

            String namespace = extractNamespace(object);
            Map<String, Set<String>> nsImplications = impliedBy.get(namespace);
            if (nsImplications != null) {
                Set<String> higherRelations = nsImplications.getOrDefault(relation, Set.of());
                for (String higher : higherRelations) {
                    String step = object + "#" + relation + " <= " + object + "#" + higher;
                    path.add(step);
                    if (dfsCheck(targetSubject, object, higher, depth + 1, visited, path, cycleFlag)) {
                        return true;
                    }
                    path.remove(path.size() - 1);
                }
            }

            return false;
        } finally {
            visited.remove(key);
        }
    }

    private static boolean matchesDirectOrWildcard(String tupleSubject, String targetSubject) {
        if (tupleSubject.equals(targetSubject) || "*".equals(tupleSubject)) {
            return true;
        }
        if (tupleSubject.endsWith(":*")) {
            String prefix = tupleSubject.substring(0, tupleSubject.length() - 1); // includes ':'
            return targetSubject.startsWith(prefix);
        }
        return false;
    }

    private static String extractNamespace(String object) {
        int colon = object.indexOf(':');
        return colon > 0 ? object.substring(0, colon) : object;
    }

    private static String requireNonBlank(String value, String field) {
        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException(field + " must not be null or blank");
        }
        return value.trim();
    }

    private record ObjectRelationKey(String object, String relation) {
    }
}
