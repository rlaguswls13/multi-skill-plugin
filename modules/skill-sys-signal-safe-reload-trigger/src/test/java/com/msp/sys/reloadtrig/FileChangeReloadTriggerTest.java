package com.msp.sys.reloadtrig;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class FileChangeReloadTriggerTest {

    @Test
    void triggersOnlyWhenFileContentActuallyChanges(@TempDir Path dir) throws Exception {
        Path cfg = dir.resolve("app.conf");
        Files.writeString(cfg, "mode=v1", StandardCharsets.UTF_8);

        var count = new AtomicInteger();
        var trigger = new FileChangeReloadTrigger(cfg).onReload(b -> count.incrementAndGet());

        assertTrue(trigger.pollAndTriggerIfChanged());
        assertFalse(trigger.pollAndTriggerIfChanged()); // unchanged content
        assertEquals(1, count.get());

        Files.writeString(cfg, "mode=v2", StandardCharsets.UTF_8);
        assertTrue(trigger.pollAndTriggerIfChanged());
        assertEquals(2, count.get());
    }

    @Test
    void returnsFalseWhenFileDoesNotExist(@TempDir Path dir) throws Exception {
        var trigger = new FileChangeReloadTrigger(dir.resolve("missing.conf"));
        assertFalse(trigger.pollAndTriggerIfChanged());
    }

    @Test
    void deliversUpdatedPayloadBytesToListeners(@TempDir Path dir) throws Exception {
        Path cfg = dir.resolve("data.txt");
        Files.writeString(cfg, "hello", StandardCharsets.UTF_8);
        String[] seen = new String[1];
        var trigger = new FileChangeReloadTrigger(cfg).onReload(b -> seen[0] = new String(b, StandardCharsets.UTF_8));
        trigger.pollAndTriggerIfChanged();
        assertEquals("hello", seen[0]);
    }
}
