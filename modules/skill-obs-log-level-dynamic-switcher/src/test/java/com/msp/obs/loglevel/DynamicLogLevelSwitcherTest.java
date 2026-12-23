package com.msp.obs.loglevel;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class DynamicLogLevelSwitcherTest {

    @Test
    void resolvesHierarchicalParentPrefix() {
        var sw = new DynamicLogLevelSwitcher(DynamicLogLevelSwitcher.Level.INFO);
        sw.setLevel("com.msp.http", DynamicLogLevelSwitcher.Level.DEBUG);
        assertEquals(DynamicLogLevelSwitcher.Level.DEBUG, sw.effectiveLevel("com.msp.http.Client"));
        assertEquals(DynamicLogLevelSwitcher.Level.INFO, sw.effectiveLevel("com.msp.sql.Pool"));
    }

    @Test
    void supportsOffAndClear() {
        var sw = new DynamicLogLevelSwitcher(DynamicLogLevelSwitcher.Level.INFO);
        sw.setLevel("noisy", DynamicLogLevelSwitcher.Level.OFF);
        assertFalse(sw.isEnabled("noisy.logger", DynamicLogLevelSwitcher.Level.ERROR));
        sw.clearLevel("noisy");
        assertTrue(sw.isEnabled("noisy.logger", DynamicLogLevelSwitcher.Level.ERROR));
    }

    @Test
    void updatesRootLevelAndSnapshots() {
        var sw = new DynamicLogLevelSwitcher(DynamicLogLevelSwitcher.Level.WARN);
        assertFalse(sw.isEnabled("app", DynamicLogLevelSwitcher.Level.INFO));
        sw.setRootLevel(DynamicLogLevelSwitcher.Level.TRACE);
        assertTrue(sw.isEnabled("app", DynamicLogLevelSwitcher.Level.TRACE));
        sw.setLevel("b", DynamicLogLevelSwitcher.Level.ERROR);
        assertEquals(1, sw.snapshot().size());
    }
}
