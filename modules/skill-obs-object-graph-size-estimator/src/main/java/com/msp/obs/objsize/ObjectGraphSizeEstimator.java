package com.msp.obs.objsize;

import java.lang.reflect.Array;
import java.util.ArrayDeque;
import java.util.Collection;
import java.util.Collections;
import java.util.Deque;
import java.util.IdentityHashMap;
import java.util.Map;
import java.util.Set;

/**
 * Pure Java 64-bit JVM (compressed OOPs) object graph size estimator.
 * Safely estimates memory footprint of Strings, arrays, primitives, Collections, and Maps
 * with identity-based cycle detection and no {@code java.lang.instrument} agent required.
 */
public final class ObjectGraphSizeEstimator {

    private static final long OBJECT_HEADER = 16L;
    private static final long ARRAY_HEADER = 16L;
    private static final long REF_SIZE = 4L;

    public record EstimateResult(long estimatedBytes, int objectCount) {}

    private ObjectGraphSizeEstimator() {
    }

    public static EstimateResult estimate(Object root) {
        if (root == null) {
            return new EstimateResult(0L, 0);
        }
        Set<Object> visited = Collections.newSetFromMap(new IdentityHashMap<>());
        Deque<Object> queue = new ArrayDeque<>();
        visited.add(root);
        queue.add(root);

        long totalBytes = 0L;
        while (!queue.isEmpty()) {
            Object cur = queue.poll();
            totalBytes += shallowAndEnqueue(cur, visited, queue);
        }
        return new EstimateResult(totalBytes, visited.size());
    }

    private static long shallowAndEnqueue(Object obj, Set<Object> visited, Deque<Object> queue) {
        if (obj instanceof String s) {
            return align8(OBJECT_HEADER + 8L + ARRAY_HEADER + (long) s.length() * 2L);
        }
        if (obj instanceof Number || obj instanceof Boolean || obj instanceof Character) {
            return align8(OBJECT_HEADER + 8L);
        }
        Class<?> cls = obj.getClass();
        if (cls.isArray()) {
            int len = Array.getLength(obj);
            Class<?> comp = cls.getComponentType();
            if (comp.isPrimitive()) {
                return align8(ARRAY_HEADER + (long) len * primitiveSize(comp));
            }
            for (int i = 0; i < len; i++) {
                enqueueIfNew(Array.get(obj, i), visited, queue);
            }
            return align8(ARRAY_HEADER + (long) len * REF_SIZE);
        }
        if (obj instanceof Collection<?> col) {
            for (Object item : col) {
                enqueueIfNew(item, visited, queue);
            }
            return align8(OBJECT_HEADER + 16L + (long) col.size() * REF_SIZE);
        }
        if (obj instanceof Map<?, ?> map) {
            for (Map.Entry<?, ?> e : map.entrySet()) {
                enqueueIfNew(e.getKey(), visited, queue);
                enqueueIfNew(e.getValue(), visited, queue);
            }
            return align8(OBJECT_HEADER + 32L + (long) map.size() * 32L);
        }
        return align8(OBJECT_HEADER + 16L);
    }

    private static void enqueueIfNew(Object child, Set<Object> visited, Deque<Object> queue) {
        if (child != null && visited.add(child)) {
            queue.add(child);
        }
    }

    private static int primitiveSize(Class<?> comp) {
        if (comp == byte.class || comp == boolean.class) return 1;
        if (comp == short.class || comp == char.class) return 2;
        if (comp == int.class || comp == float.class) return 4;
        return 8;
    }

    private static long align8(long bytes) {
        return (bytes + 7L) & ~7L;
    }
}
