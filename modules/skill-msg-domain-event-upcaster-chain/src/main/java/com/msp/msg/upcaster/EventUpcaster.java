package com.msp.msg.upcaster;

import java.util.List;
import java.util.Objects;
import java.util.function.Function;

/**
 * Single-step schema upcaster transforming a {@link VersionedEvent} from a source
 * {@code (sourceEventType, fromVersion)} to zero, one, or many events of
 * {@code (targetEventType, toVersion)}.
 */
public interface EventUpcaster {

    String sourceEventType();

    int fromVersion();

    String targetEventType();

    int toVersion();

    List<VersionedEvent> upcast(VersionedEvent event);

    static EventUpcaster oneToOne(
            String eventType,
            int fromVersion,
            int toVersion,
            Function<VersionedEvent, VersionedEvent> transformer
    ) {
        Objects.requireNonNull(transformer, "transformer must not be null");
        return of(eventType, fromVersion, eventType, toVersion, event -> {
            VersionedEvent out = Objects.requireNonNull(transformer.apply(event), "upcaster returned null event");
            return List.of(out);
        });
    }

    static EventUpcaster oneToMany(
            String eventType,
            int fromVersion,
            int toVersion,
            Function<VersionedEvent, List<VersionedEvent>> splitter
    ) {
        Objects.requireNonNull(splitter, "splitter must not be null");
        return of(eventType, fromVersion, eventType, toVersion, splitter);
    }

    static EventUpcaster drop(String eventType, int fromVersion, int toVersion) {
        return of(eventType, fromVersion, eventType, toVersion, event -> List.of());
    }

    static EventUpcaster of(
            String sourceEventType,
            int fromVersion,
            String targetEventType,
            int toVersion,
            Function<VersionedEvent, List<VersionedEvent>> transformer
    ) {
        if (sourceEventType == null || sourceEventType.isBlank()) {
            throw new IllegalArgumentException("sourceEventType must not be blank");
        }
        if (targetEventType == null || targetEventType.isBlank()) {
            throw new IllegalArgumentException("targetEventType must not be blank");
        }
        if (fromVersion < 1 || toVersion < 1) {
            throw new IllegalArgumentException("versions must be >= 1");
        }
        Objects.requireNonNull(transformer, "transformer must not be null");

        return new EventUpcaster() {
            @Override
            public String sourceEventType() {
                return sourceEventType;
            }

            @Override
            public int fromVersion() {
                return fromVersion;
            }

            @Override
            public String targetEventType() {
                return targetEventType;
            }

            @Override
            public int toVersion() {
                return toVersion;
            }

            @Override
            public List<VersionedEvent> upcast(VersionedEvent event) {
                List<VersionedEvent> result = transformer.apply(event);
                return result == null ? List.of() : List.copyOf(result);
            }
        };
    }
}
