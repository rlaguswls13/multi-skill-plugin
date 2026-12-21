package com.msp.cloud.spiguard;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.function.Supplier;

/**
 * Pure Java fault-isolated Plugin SPI Loader Guard.
 * Filters candidate SPI providers by allowed package prefixes, isolates instantiation failures,
 * and returns both loaded providers and structured rejection diagnostics.
 */
public final class PluginSpiLoaderGuard {

    public record ProviderCandidate<T>(String className, int apiVersion, Supplier<T> instantiator) {}

    public record Rejection(String className, String reason) {}

    public record LoadReport<T>(List<T> loaded, List<Rejection> rejected) {}

    private final Set<String> allowedPackagePrefixes;
    private final int minApiVersion;
    private final int maxApiVersion;

    public PluginSpiLoaderGuard(Set<String> allowedPackagePrefixes, int minApiVersion, int maxApiVersion) {
        this.allowedPackagePrefixes = allowedPackagePrefixes == null ? Set.of() : Set.copyOf(allowedPackagePrefixes);
        if (minApiVersion > maxApiVersion) throw new IllegalArgumentException("minApiVersion > maxApiVersion");
        this.minApiVersion = minApiVersion;
        this.maxApiVersion = maxApiVersion;
    }

    public <T> LoadReport<T> load(List<ProviderCandidate<T>> candidates) {
        Objects.requireNonNull(candidates, "candidates");
        List<T> loaded = new ArrayList<>();
        List<Rejection> rejected = new ArrayList<>();

        for (ProviderCandidate<T> c : candidates) {
            if (!isPackageAllowed(c.className())) {
                rejected.add(new Rejection(c.className(), "Package not in allowlist"));
                continue;
            }
            if (c.apiVersion() < minApiVersion || c.apiVersion() > maxApiVersion) {
                rejected.add(new Rejection(c.className(),
                        "API version " + c.apiVersion() + " outside [" + minApiVersion + ", " + maxApiVersion + "]"));
                continue;
            }
            try {
                T instance = Objects.requireNonNull(c.instantiator().get(), "instantiator returned null");
                loaded.add(instance);
            } catch (Throwable t) {
                rejected.add(new Rejection(c.className(), "Instantiation failed: " + t.getMessage()));
            }
        }
        return new LoadReport<>(List.copyOf(loaded), List.copyOf(rejected));
    }

    private boolean isPackageAllowed(String className) {
        if (className == null || className.isBlank()) return false;
        if (allowedPackagePrefixes.isEmpty()) return true;
        for (String prefix : allowedPackagePrefixes) {
            if (className.startsWith(prefix)) return true;
        }
        return false;
    }
}
