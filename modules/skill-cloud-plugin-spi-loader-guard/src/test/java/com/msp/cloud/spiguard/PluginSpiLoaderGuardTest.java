package com.msp.cloud.spiguard;

import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

class PluginSpiLoaderGuardTest {

    @Test
    void loadsAllowedCompatibleProvidersAndRejectsOthers() {
        var guard = new PluginSpiLoaderGuard(Set.of("com.msp.plugin."), 1, 2);
        var report = guard.load(List.of(
                new PluginSpiLoaderGuard.ProviderCandidate<>("com.msp.plugin.Good", 2, () -> "ok"),
                new PluginSpiLoaderGuard.ProviderCandidate<>("evil.Untrusted", 2, () -> "bad"),
                new PluginSpiLoaderGuard.ProviderCandidate<>("com.msp.plugin.Old", 0, () -> "old"),
                new PluginSpiLoaderGuard.ProviderCandidate<>("com.msp.plugin.Crash", 1, () -> {
                    throw new IllegalStateException("init boom");
                })
        ));
        assertEquals(List.of("ok"), report.loaded());
        assertEquals(3, report.rejected().size());
    }

    @Test
    void allowsAnyPackageWhenPrefixSetEmpty() {
        var guard = new PluginSpiLoaderGuard(Set.of(), 1, 1);
        var report = guard.load(List.of(new PluginSpiLoaderGuard.ProviderCandidate<>("any.Pkg", 1, () -> "v")));
        assertEquals(1, report.loaded().size());
    }

    @Test
    void rejectsInvertedApiVersionRange() {
        assertThrows(IllegalArgumentException.class, () -> new PluginSpiLoaderGuard(Set.of(), 3, 1));
    }
}
