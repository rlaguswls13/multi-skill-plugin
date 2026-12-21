package com.msp.cloud.di;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.function.Function;

/**
 * Pure Java zero-reflection lightweight Dependency Injection container.
 * Supports singleton and prototype bindings with explicit circular-dependency detection.
 */
public final class LightweightDiContainer {

    public enum Scope { SINGLETON, PROTOTYPE }

    private record Binding<T>(Scope scope, Function<LightweightDiContainer, T> factory) {}

    private final Map<Class<?>, Binding<?>> bindings = new HashMap<>();
    private final Map<Class<?>, Object> singletons = new HashMap<>();
    private final ThreadLocal<Set<Class<?>>> resolving = ThreadLocal.withInitial(HashSet::new);

    public <T> LightweightDiContainer registerSingleton(Class<T> type, Function<LightweightDiContainer, T> factory) {
        Objects.requireNonNull(type, "type");
        Objects.requireNonNull(factory, "factory");
        bindings.put(type, new Binding<>(Scope.SINGLETON, factory));
        singletons.remove(type);
        return this;
    }

    public <T> LightweightDiContainer registerPrototype(Class<T> type, Function<LightweightDiContainer, T> factory) {
        Objects.requireNonNull(type, "type");
        Objects.requireNonNull(factory, "factory");
        bindings.put(type, new Binding<>(Scope.PROTOTYPE, factory));
        return this;
    }

    public <T> LightweightDiContainer registerInstance(Class<T> type, T instance) {
        Objects.requireNonNull(type, "type");
        Objects.requireNonNull(instance, "instance");
        bindings.put(type, new Binding<>(Scope.SINGLETON, c -> instance));
        singletons.put(type, instance);
        return this;
    }

    @SuppressWarnings("unchecked")
    public <T> T resolve(Class<T> type) {
        Objects.requireNonNull(type, "type");
        Binding<?> binding = bindings.get(type);
        if (binding == null) {
            throw new IllegalArgumentException("No binding registered for " + type.getName());
        }
        if (binding.scope() == Scope.SINGLETON) {
            Object cached = singletons.get(type);
            if (cached != null) return (T) cached;
        }
        Set<Class<?>> active = resolving.get();
        if (!active.add(type)) {
            throw new IllegalStateException("Circular dependency detected involving " + type.getName());
        }
        try {
            T instance = (T) Objects.requireNonNull(binding.factory().apply(this), "factory returned null");
            if (binding.scope() == Scope.SINGLETON) {
                singletons.put(type, instance);
            }
            return instance;
        } finally {
            active.remove(type);
        }
    }
}
