package com.msp.val.rebac;

import org.junit.jupiter.api.Test;

import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

class ZanzibarRebacGraphTest {

    @Test
    void directTupleCheckAndDelete() {
        ZanzibarRebacGraph graph = new ZanzibarRebacGraph()
                .writeTuple("doc:budget", "viewer", "user:alice");

        assertTrue(graph.check("user:alice", "viewer", "doc:budget"));
        assertFalse(graph.check("user:bob", "viewer", "doc:budget"));
        assertFalse(graph.check("user:alice", "editor", "doc:budget"));

        assertTrue(graph.deleteTuple("doc:budget", "viewer", "user:alice"));
        assertFalse(graph.check("user:alice", "viewer", "doc:budget"));
        assertFalse(graph.deleteTuple("doc:budget", "viewer", "user:alice"));
    }

    @Test
    void transitiveUsersetGroupExpansionResolvesMultiHopPath() {
        ZanzibarRebacGraph graph = new ZanzibarRebacGraph()
                .writeTuple("doc:roadmap", "viewer", "group:engineering#member")
                .writeTuple("group:engineering", "member", "team:backend#member")
                .writeTuple("team:backend", "member", "user:alice");

        CheckResult result = graph.checkWithTrace("user:alice", "viewer", "doc:roadmap");
        assertTrue(result.allowed());
        assertFalse(result.cycleDetected());
        assertEquals(3, result.resolutionPath().size());
        assertEquals("doc:roadmap#viewer -> group:engineering#member", result.resolutionPath().get(0));
        assertEquals("team:backend#member -> user:alice", result.resolutionPath().get(2));
    }

    @Test
    void cycleGuardPreventsInfiniteLoopOnCyclicGroups() {
        ZanzibarRebacGraph graph = new ZanzibarRebacGraph()
                .writeTuple("doc:secret", "viewer", "group:a#member")
                .writeTuple("group:a", "member", "group:b#member")
                .writeTuple("group:b", "member", "group:a#member");

        CheckResult result = graph.checkWithTrace("user:eve", "viewer", "doc:secret");
        assertFalse(result.allowed());
        assertTrue(result.cycleDetected());
        assertTrue(result.resolutionPath().isEmpty());
    }

    @Test
    void impliedRelationsPropagateOwnerToEditorToViewer() {
        ZanzibarRebacGraph graph = new ZanzibarRebacGraph()
                .addImpliedRelation("doc", "owner", "editor")
                .addImpliedRelation("doc", "editor", "viewer")
                .writeTuple("doc:spec", "owner", "user:carol");

        assertTrue(graph.check("user:carol", "owner", "doc:spec"));
        assertTrue(graph.check("user:carol", "editor", "doc:spec"));
        assertTrue(graph.check("user:carol", "viewer", "doc:spec"));
        assertFalse(graph.check("user:dave", "viewer", "doc:spec"));
    }

    @Test
    void wildcardSubjectsAndListObjectsWork() {
        ZanzibarRebacGraph graph = new ZanzibarRebacGraph()
                .writeTuple("doc:public", "viewer", "user:*")
                .writeTuple("doc:private", "viewer", "user:alice")
                .writeTuple("folder:root", "viewer", "user:alice");

        assertTrue(graph.check("user:bob", "viewer", "doc:public"));
        assertFalse(graph.check("service:bot", "viewer", "doc:public"));
        assertEquals(Set.of("doc:public", "doc:private"), graph.listObjects("user:alice", "viewer", "doc"));
        assertEquals(Set.of("doc:public"), graph.listObjects("user:bob", "viewer", "doc"));
    }

    @Test
    void rejectsInvalidArguments() {
        assertThrows(IllegalArgumentException.class, () -> new ZanzibarRebacGraph(0));
        ZanzibarRebacGraph graph = new ZanzibarRebacGraph();
        assertThrows(IllegalArgumentException.class, () -> graph.writeTuple("", "viewer", "user:alice"));
        assertThrows(IllegalArgumentException.class, () -> graph.writeTuple("doc:1", "  ", "user:alice"));
        assertThrows(IllegalArgumentException.class, () -> graph.check(null, "viewer", "doc:1"));
    }
}
