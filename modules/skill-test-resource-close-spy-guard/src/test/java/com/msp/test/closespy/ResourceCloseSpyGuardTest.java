package com.msp.test.closespy;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class ResourceCloseSpyGuardTest {

    @Test
    void passesWhenAllTrackedResourcesAreClosed() throws Exception {
        var guard = new ResourceCloseSpyGuard();
        try (var r1 = guard.track("db-conn", () -> {});
             var r2 = guard.track("file-stream", () -> {})) {
            assertEquals(2, guard.unclosedLabels().size());
        }
        assertDoesNotThrow(guard::assertAllClosed);
        assertEquals(List.of(), guard.doubleClosedLabels());
    }

    @Test
    void failsAssertionOnUnclosedResource() {
        var guard = new ResourceCloseSpyGuard();
        guard.track("leaked-socket", () -> {});
        assertEquals(List.of("leaked-socket"), guard.unclosedLabels());
        assertThrows(AssertionError.class, guard::assertAllClosed);
    }

    @Test
    void detectsDoubleClose() throws Exception {
        var guard = new ResourceCloseSpyGuard();
        var r = guard.track("dup-close", () -> {});
        r.close();
        r.close();
        assertEquals(2, r.closeCount());
        assertEquals(List.of("dup-close"), guard.doubleClosedLabels());
    }
}
