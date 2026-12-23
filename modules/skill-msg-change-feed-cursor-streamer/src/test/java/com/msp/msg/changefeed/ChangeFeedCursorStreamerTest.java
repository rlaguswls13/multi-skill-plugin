package com.msp.msg.changefeed;

import org.junit.jupiter.api.Test;

import java.time.Instant;

import static org.junit.jupiter.api.Assertions.*;

class ChangeFeedCursorStreamerTest {

    @Test
    void streamsIncrementallyWithCursorAndHasMore() {
        ChangeFeedCursorStreamer<String> feed = new ChangeFeedCursorStreamer<>();
        Instant t = Instant.parse("2026-01-01T00:00:00Z");
        feed.append("e1", "v1", t);
        feed.append("e2", "v2", t.plusSeconds(1));
        feed.append("e3", "v3", t.plusSeconds(2));

        var page1 = feed.poll(0, 2);
        assertEquals(2, page1.events().size());
        assertEquals(2L, page1.nextCursor());
        assertTrue(page1.hasMore());

        var page2 = feed.poll(page1.nextCursor(), 2);
        assertEquals(1, page2.events().size());
        assertEquals("e3", page2.events().get(0).entityId());
        assertEquals(3L, page2.nextCursor());
        assertFalse(page2.hasMore());
    }

    @Test
    void returnsEmptyPageWhenCaughtUp() {
        ChangeFeedCursorStreamer<String> feed = new ChangeFeedCursorStreamer<>();
        feed.append("e1", "v1", Instant.EPOCH);
        var page = feed.poll(1, 10);
        assertTrue(page.events().isEmpty());
        assertEquals(1L, page.nextCursor());
        assertFalse(page.hasMore());
    }

    @Test
    void rejectsInvalidCursorOrLimit() {
        ChangeFeedCursorStreamer<String> feed = new ChangeFeedCursorStreamer<>();
        assertThrows(IllegalArgumentException.class, () -> feed.poll(-1, 5));
        assertThrows(IllegalArgumentException.class, () -> feed.poll(0, 0));
    }
}
