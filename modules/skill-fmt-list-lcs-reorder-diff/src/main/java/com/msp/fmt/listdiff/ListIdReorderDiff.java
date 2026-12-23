package com.msp.fmt.listdiff;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.function.Function;

/**
 * ID-keyed object list diff engine detecting Added, Removed, Updated, and Moved (reordered) elements.
 */
public final class ListIdReorderDiff {

    public record MovedItem<T, ID>(ID id, int fromIndex, int toIndex, T item) {
    }

    public record UpdatedItem<T, ID>(ID id, T before, T after) {
    }

    public record ListDiff<T, ID>(
            List<T> added,
            List<T> removed,
            List<UpdatedItem<T, ID>> updated,
            List<MovedItem<T, ID>> moved
    ) {
        public boolean hasChanges() {
            return !added.isEmpty() || !removed.isEmpty() || !updated.isEmpty() || !moved.isEmpty();
        }
    }

    private ListIdReorderDiff() {
    }

    public static <T, ID> ListDiff<T, ID> diff(List<T> before, List<T> after, Function<T, ID> idExtractor) {
        Objects.requireNonNull(before, "before must not be null");
        Objects.requireNonNull(after, "after must not be null");
        Objects.requireNonNull(idExtractor, "idExtractor must not be null");

        Map<ID, Integer> beforeIdx = new LinkedHashMap<>();
        Map<ID, T> beforeMap = new LinkedHashMap<>();
        for (int i = 0; i < before.size(); i++) {
            T item = before.get(i);
            ID id = idExtractor.apply(item);
            beforeIdx.put(id, i);
            beforeMap.put(id, item);
        }

        Map<ID, Integer> afterIdx = new LinkedHashMap<>();
        List<T> added = new ArrayList<>();
        List<UpdatedItem<T, ID>> updated = new ArrayList<>();
        List<MovedItem<T, ID>> moved = new ArrayList<>();

        for (int i = 0; i < after.size(); i++) {
            T item = after.get(i);
            ID id = idExtractor.apply(item);
            afterIdx.put(id, i);
            if (!beforeMap.containsKey(id)) {
                added.add(item);
            } else {
                T prev = beforeMap.get(id);
                if (!Objects.equals(prev, item)) {
                    updated.add(new UpdatedItem<>(id, prev, item));
                }
                int oldPos = beforeIdx.get(id);
                if (oldPos != i) {
                    moved.add(new MovedItem<>(id, oldPos, i, item));
                }
            }
        }

        List<T> removed = new ArrayList<>();
        for (var e : beforeMap.entrySet()) {
            if (!afterIdx.containsKey(e.getKey())) {
                removed.add(e.getValue());
            }
        }
        return new ListDiff<>(List.copyOf(added), List.copyOf(removed), List.copyOf(updated), List.copyOf(moved));
    }
}
