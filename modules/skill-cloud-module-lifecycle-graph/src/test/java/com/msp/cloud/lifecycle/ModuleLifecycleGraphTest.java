package com.msp.cloud.lifecycle;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

class ModuleLifecycleGraphTest {

    @Test
    void startsInDependencyOrderAndStopsInReverseOrder() {
        List<String> events = new ArrayList<>();
        var graph = new ModuleLifecycleGraph()
                .register("http", Set.of("db", "cache"), () -> events.add("+http"), () -> events.add("-http"))
                .register("db", Set.of(), () -> events.add("+db"), () -> events.add("-db"))
                .register("cache", Set.of("db"), () -> events.add("+cache"), () -> events.add("-cache"));

        assertEquals(List.of("db", "cache", "http"), graph.startAll());
        assertEquals(List.of("http", "cache", "db"), graph.stopAll());
        assertEquals(List.of("+db", "+cache", "+http", "-http", "-cache", "-db"), events);
    }

    @Test
    void rollsBackStartedModulesOnStartupFailure() {
        List<String> events = new ArrayList<>();
        var graph = new ModuleLifecycleGraph()
                .register("db", Set.of(), () -> events.add("+db"), () -> events.add("-db"))
                .register("api", Set.of("db"), () -> { throw new IllegalStateException("bind failed"); }, () -> events.add("-api"));

        assertThrows(IllegalStateException.class, graph::startAll);
        assertEquals(List.of("+db", "-db"), events);
    }

    @Test
    void detectsDependencyCycles() {
        var graph = new ModuleLifecycleGraph()
                .register("a", Set.of("b"), () -> {}, () -> {})
                .register("b", Set.of("a"), () -> {}, () -> {});
        assertThrows(IllegalStateException.class, graph::startAll);
    }
}
