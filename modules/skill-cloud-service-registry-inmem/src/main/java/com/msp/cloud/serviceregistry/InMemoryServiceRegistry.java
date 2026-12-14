package com.msp.cloud.serviceregistry;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.Consumer;

/**
 * In-memory service registry with heartbeat TTL expiration, tag/metadata filtering,
 * and lifecycle change listeners (Pure Java 21).
 */
public final class InMemoryServiceRegistry {

    public enum EventType {
        REGISTERED, DEREGISTERED, EXPIRED
    }

    public record ServiceInstance(String serviceName, String instanceId, String host, int port,
                                  Set<String> tags, Map<String, String> metadata,
                                  Instant registeredAt, Instant lastHeartbeatAt, Duration ttl) {
        public ServiceInstance {
            Objects.requireNonNull(serviceName, "serviceName");
            Objects.requireNonNull(instanceId, "instanceId");
            Objects.requireNonNull(host, "host");
            tags = tags == null ? Set.of() : Set.copyOf(tags);
            metadata = metadata == null ? Map.of() : Collections.unmodifiableMap(new LinkedHashMap<>(metadata));
            Objects.requireNonNull(registeredAt, "registeredAt");
            Objects.requireNonNull(lastHeartbeatAt, "lastHeartbeatAt");
            Objects.requireNonNull(ttl, "ttl");
        }

        public boolean isExpiredAt(Instant now) {
            return !lastHeartbeatAt.plus(ttl).isAfter(now);
        }

        public ServiceInstance withHeartbeat(Instant heartbeatAt) {
            return new ServiceInstance(serviceName, instanceId, host, port, tags, metadata, registeredAt, heartbeatAt, ttl);
        }
    }

    public record RegistryEvent(EventType type, ServiceInstance instance, Instant occurredAt) {
    }

    private final Clock clock;
    private final Map<String, ServiceInstance> instances = new ConcurrentHashMap<>();
    private final List<Consumer<RegistryEvent>> listeners = new CopyOnWriteArrayList<>();

    public InMemoryServiceRegistry() {
        this(Clock.systemUTC());
    }

    public InMemoryServiceRegistry(Clock clock) {
        this.clock = Objects.requireNonNull(clock, "clock");
    }

    public void addListener(Consumer<RegistryEvent> listener) {
        listeners.add(Objects.requireNonNull(listener, "listener"));
    }

    public ServiceInstance register(String serviceName, String instanceId, String host, int port,
                                    Set<String> tags, Map<String, String> metadata, Duration ttl) {
        if (ttl == null || ttl.isZero() || ttl.isNegative()) {
            throw new IllegalArgumentException("ttl must be positive");
        }
        Instant now = clock.instant();
        ServiceInstance inst = new ServiceInstance(serviceName, instanceId, host, port, tags, metadata, now, now, ttl);
        instances.put(key(serviceName, instanceId), inst);
        emit(new RegistryEvent(EventType.REGISTERED, inst, now));
        return inst;
    }

    public boolean heartbeat(String serviceName, String instanceId) {
        Instant now = clock.instant();
        String k = key(serviceName, instanceId);
        ServiceInstance updated = instances.computeIfPresent(k, (ignored, current) ->
                current.isExpiredAt(now) ? current : current.withHeartbeat(now));
        return updated != null && !updated.isExpiredAt(now);
    }

    public boolean deregister(String serviceName, String instanceId) {
        ServiceInstance removed = instances.remove(key(serviceName, instanceId));
        if (removed != null) {
            emit(new RegistryEvent(EventType.DEREGISTERED, removed, clock.instant()));
            return true;
        }
        return false;
    }

    public int evictExpired() {
        Instant now = clock.instant();
        int evicted = 0;
        for (Map.Entry<String, ServiceInstance> e : new ArrayList<>(instances.entrySet())) {
            if (e.getValue().isExpiredAt(now) && instances.remove(e.getKey(), e.getValue())) {
                evicted++;
                emit(new RegistryEvent(EventType.EXPIRED, e.getValue(), now));
            }
        }
        return evicted;
    }

    public List<ServiceInstance> discover(String serviceName) {
        return discover(serviceName, Set.of(), Map.of());
    }

    public List<ServiceInstance> discover(String serviceName, Set<String> requiredTags, Map<String, String> requiredMetadata) {
        Objects.requireNonNull(serviceName, "serviceName");
        Instant now = clock.instant();
        List<ServiceInstance> result = new ArrayList<>();
        for (ServiceInstance inst : instances.values()) {
            if (!inst.serviceName().equals(serviceName) || inst.isExpiredAt(now)) {
                continue;
            }
            if (requiredTags != null && !inst.tags().containsAll(requiredTags)) {
                continue;
            }
            if (requiredMetadata != null && !matchesMetadata(inst.metadata(), requiredMetadata)) {
                continue;
            }
            result.add(inst);
        }
        result.sort((a, b) -> a.instanceId().compareTo(b.instanceId()));
        return Collections.unmodifiableList(result);
    }

    public Optional<ServiceInstance> find(String serviceName, String instanceId) {
        ServiceInstance inst = instances.get(key(serviceName, instanceId));
        if (inst == null || inst.isExpiredAt(clock.instant())) {
            return Optional.empty();
        }
        return Optional.of(inst);
    }

    private static boolean matchesMetadata(Map<String, String> actual, Map<String, String> required) {
        for (Map.Entry<String, String> e : required.entrySet()) {
            if (!Objects.equals(actual.get(e.getKey()), e.getValue())) {
                return false;
            }
        }
        return true;
    }

    private void emit(RegistryEvent event) {
        for (Consumer<RegistryEvent> listener : listeners) {
            listener.accept(event);
        }
    }

    private static String key(String serviceName, String instanceId) {
        return Objects.requireNonNull(serviceName, "serviceName") + "::" + Objects.requireNonNull(instanceId, "instanceId");
    }
}
