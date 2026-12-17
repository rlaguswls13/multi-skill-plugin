package com.msp.msg.schemaenv;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;

/**
 * Pure Java versioned message schema envelope registry.
 * Registers subject schema versions with required fields, validates backward compatibility
 * (no removed required fields), and wraps payloads into typed envelopes.
 */
public final class SchemaEnvelopeRegistry {

    public record SchemaDefinition(String subject, int version, Set<String> requiredFields) {
        public SchemaDefinition {
            if (subject == null || subject.isBlank()) throw new IllegalArgumentException("subject blank");
            if (version <= 0) throw new IllegalArgumentException("version must be > 0");
            requiredFields = requiredFields == null ? Set.of() : Set.copyOf(requiredFields);
        }
    }

    public record MessageEnvelope(String subject, int schemaVersion, Map<String, Object> payload) {
        public MessageEnvelope {
            payload = Map.copyOf(payload);
        }
    }

    private final Map<String, Map<Integer, SchemaDefinition>> registry = new LinkedHashMap<>();

    public synchronized SchemaDefinition register(String subject, Set<String> requiredFields) {
        Map<Integer, SchemaDefinition> versions = registry.computeIfAbsent(subject, k -> new LinkedHashMap<>());
        int nextVersion = versions.size() + 1;
        SchemaDefinition def = new SchemaDefinition(subject, nextVersion, requiredFields);
        versions.put(nextVersion, def);
        return def;
    }

    public synchronized boolean isBackwardCompatible(String subject, Set<String> candidateRequiredFields) {
        Optional<SchemaDefinition> latest = latest(subject);
        if (latest.isEmpty()) return true;
        // Backward compatible: new schema must not require fields that older producers do not send
        return latest.get().requiredFields().containsAll(candidateRequiredFields);
    }

    public synchronized Optional<SchemaDefinition> latest(String subject) {
        Map<Integer, SchemaDefinition> versions = registry.get(subject);
        if (versions == null || versions.isEmpty()) return Optional.empty();
        return Optional.ofNullable(versions.get(versions.size()));
    }

    public synchronized MessageEnvelope wrapAndValidate(String subject, int version, Map<String, Object> payload) {
        Objects.requireNonNull(payload, "payload");
        Map<Integer, SchemaDefinition> versions = registry.get(subject);
        SchemaDefinition def = versions == null ? null : versions.get(version);
        if (def == null) {
            throw new IllegalArgumentException("Unknown schema " + subject + " v" + version);
        }
        for (String req : def.requiredFields()) {
            if (!payload.containsKey(req)) {
                throw new IllegalArgumentException("Missing required field '" + req + "' for " + subject + " v" + version);
            }
        }
        return new MessageEnvelope(subject, version, payload);
    }
}
