package com.msp.sys.tailf;

import java.util.Objects;

/**
 * Event emitted by {@link TailFLogFollower#pollEvents()}.
 *
 * @param kind   event category
 * @param line   decoded line text for {@link Kind#LINE}, or {@code null} for lifecycle events
 * @param offset file byte offset associated with the event
 */
public record TailFEvent(Kind kind, String line, long offset) {

    public enum Kind {
        LINE,
        ROTATED,
        TRUNCATED,
        FILE_APPEARED,
        FILE_MISSING
    }

    public TailFEvent {
        Objects.requireNonNull(kind, "kind must not be null");
        if (offset < 0) {
            throw new IllegalArgumentException("offset must be >= 0: " + offset);
        }
    }

    public static TailFEvent line(String line, long offset) {
        return new TailFEvent(Kind.LINE, Objects.requireNonNull(line, "line must not be null"), offset);
    }

    public static TailFEvent lifecycle(Kind kind, long offset) {
        if (kind == Kind.LINE) {
            throw new IllegalArgumentException("Use TailFEvent.line(...) for LINE events");
        }
        return new TailFEvent(kind, null, offset);
    }
}
