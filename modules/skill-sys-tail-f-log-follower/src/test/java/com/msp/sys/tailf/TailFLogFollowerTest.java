package com.msp.sys.tailf;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.nio.file.StandardOpenOption;
import java.time.Duration;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class TailFLogFollowerTest {

    @Test
    void readsAppendedLinesIncrementallyWithPartialLineBuffering(@TempDir Path tempDir) throws IOException {
        Path log = tempDir.resolve("app.log");
        Files.writeString(log, "line-1\nline-2\r\npartial-", StandardCharsets.UTF_8);

        try (TailFLogFollower follower = TailFLogFollower.openFromStart(log)) {
            assertEquals(List.of("line-1", "line-2"), follower.pollNewLines());
            assertTrue(follower.pollNewLines().isEmpty());

            Files.writeString(log, "completed\nline-4\n", StandardCharsets.UTF_8, StandardOpenOption.APPEND);
            assertEquals(List.of("partial-completed", "line-4"), follower.pollNewLines());
        }
    }

    @Test
    void startsFromEndWhenConfigured(@TempDir Path tempDir) throws IOException {
        Path log = tempDir.resolve("service.log");
        Files.writeString(log, "old-1\nold-2\n", StandardCharsets.UTF_8);

        try (TailFLogFollower follower = TailFLogFollower.openFromEnd(log)) {
            assertTrue(follower.pollNewLines().isEmpty());
            assertEquals(Files.size(log), follower.currentOffset());

            Files.writeString(log, "new-1\n", StandardCharsets.UTF_8, StandardOpenOption.APPEND);
            assertEquals(List.of("new-1"), follower.pollNewLines());
        }
    }

    @Test
    void detectsCopyTruncateRotation(@TempDir Path tempDir) throws IOException {
        Path log = tempDir.resolve("copytruncate.log");
        Files.writeString(log, "long-initial-line-0001\nlong-initial-line-0002\n", StandardCharsets.UTF_8);

        try (TailFLogFollower follower = TailFLogFollower.openFromStart(log)) {
            assertEquals(2, follower.pollNewLines().size());

            // Simulate copytruncate: overwrite with shorter content
            Files.writeString(log, "after-trunc\n", StandardCharsets.UTF_8, StandardOpenOption.TRUNCATE_EXISTING);

            List<TailFEvent> events = follower.pollEvents();
            assertEquals(TailFEvent.Kind.TRUNCATED, events.get(0).kind());
            assertEquals(TailFEvent.Kind.LINE, events.get(1).kind());
            assertEquals("after-trunc", events.get(1).line());
            assertEquals(1L, follower.rotationCount());
        }
    }

    @Test
    void detectsRenameAndRecreateRotation(@TempDir Path tempDir) throws IOException {
        Path log = tempDir.resolve("rotated.log");
        Path archived = tempDir.resolve("rotated.log.1");
        Files.writeString(log, "before-rotate-line-1\nbefore-rotate-line-2\n", StandardCharsets.UTF_8);

        try (TailFLogFollower follower = TailFLogFollower.openFromStart(log)) {
            assertEquals(List.of("before-rotate-line-1", "before-rotate-line-2"), follower.pollNewLines());

            // Rotate by moving active file and creating a brand-new file
            Files.move(log, archived, StandardCopyOption.REPLACE_EXISTING);
            Files.writeString(log, "after-rotate\n", StandardCharsets.UTF_8);

            List<TailFEvent> events = follower.pollEvents();
            assertTrue(events.stream().anyMatch(e ->
                    e.kind() == TailFEvent.Kind.ROTATED || e.kind() == TailFEvent.Kind.TRUNCATED));
            assertTrue(events.stream().anyMatch(e ->
                    e.kind() == TailFEvent.Kind.LINE && "after-rotate".equals(e.line())));
            assertEquals(1L, follower.rotationCount());
        }
    }

    @Test
    void handlesInitiallyMissingFileThatAppearsLater(@TempDir Path tempDir) throws IOException {
        Path log = tempDir.resolve("delayed.log");

        try (TailFLogFollower follower = TailFLogFollower.openFromStart(log)) {
            assertTrue(follower.pollEvents().isEmpty());

            Files.writeString(log, "hello-world\n", StandardCharsets.UTF_8);
            List<TailFEvent> events = follower.pollEvents();
            assertEquals(TailFEvent.Kind.FILE_APPEARED, events.get(0).kind());
            assertEquals("hello-world", events.get(1).line());

            Files.delete(log);
            List<TailFEvent> missingEvents = follower.pollEvents();
            assertEquals(1, missingEvents.size());
            assertEquals(TailFEvent.Kind.FILE_MISSING, missingEvents.get(0).kind());
        }
    }

    @Test
    void backgroundFollowerReceivesLinesAndClosesCleanly(@TempDir Path tempDir) throws Exception {
        Path log = tempDir.resolve("stream.log");
        Files.writeString(log, "", StandardCharsets.UTF_8);

        List<String> received = new CopyOnWriteArrayList<>();
        CountDownLatch latch = new CountDownLatch(3);

        TailFConfig config = TailFConfig.of(log, false, Duration.ofMillis(20));
        try (TailFLogFollower follower = TailFLogFollower.open(config)) {
            follower.startFollowing(line -> {
                received.add(line);
                latch.countDown();
            });

            Files.writeString(log, "evt-1\nevt-2\n", StandardCharsets.UTF_8, StandardOpenOption.APPEND);
            Files.writeString(log, "evt-3\n", StandardCharsets.UTF_8, StandardOpenOption.APPEND);

            assertTrue(latch.await(3, TimeUnit.SECONDS), "Timed out waiting for background lines");
            assertEquals(List.of("evt-1", "evt-2", "evt-3"), received);
        }
    }

    @Test
    void rejectsInvalidConfigAndClosedPolling(@TempDir Path tempDir) throws IOException {
        Path log = tempDir.resolve("invalid.log");
        assertThrows(IllegalArgumentException.class, () -> TailFConfig.of(log, true, Duration.ZERO));

        TailFLogFollower follower = TailFLogFollower.openFromStart(log);
        follower.close();
        assertTrue(follower.isClosed());
        assertThrows(IllegalStateException.class, follower::pollNewLines);
    }
}
