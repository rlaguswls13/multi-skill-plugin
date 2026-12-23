package com.msp.fmt.listdiff;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class ListIdReorderDiffTest {

    record Task(String id, String title) {}

    @Test
    void detectsAddedRemovedUpdatedAndMovedItems() {
        var before = List.of(new Task("1", "A"), new Task("2", "B"), new Task("3", "C"));
        var after = List.of(new Task("2", "B-edited"), new Task("1", "A"), new Task("4", "D"));

        var diff = ListIdReorderDiff.diff(before, after, Task::id);
        assertTrue(diff.hasChanges());
        assertEquals(List.of(new Task("4", "D")), diff.added());
        assertEquals(List.of(new Task("3", "C")), diff.removed());
        assertEquals(1, diff.updated().size());
        assertEquals("2", diff.updated().get(0).id());
        assertEquals(2, diff.moved().size());
    }

    @Test
    void reportsNoChangesForIdenticalList() {
        var list = List.of(new Task("1", "A"));
        assertFalse(ListIdReorderDiff.diff(list, list, Task::id).hasChanges());
    }

    @Test
    void rejectsNullArguments() {
        assertThrows(NullPointerException.class, () -> ListIdReorderDiff.diff(null, List.of(), Task::id));
    }
}
