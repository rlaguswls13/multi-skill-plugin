package com.msp.obs.stackcompact;

import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.Objects;
import java.util.Set;

/**
 * Configuration for {@link StackTraceRootCauseCompactor}.
 */
public final class CompactStackConfig {

    public static final Set<String> DEFAULT_COLLAPSED_PREFIXES = Collections.unmodifiableSet(new LinkedHashSet<>(
            java.util.List.of(
                    "java.",
                    "javax.",
                    "jakarta.",
                    "sun.",
                    "jdk.",
                    "com.sun.",
                    "org.springframework.",
                    "io.netty.",
                    "org.apache.catalina.",
                    "org.apache.tomcat.",
                    "org.apache.coyote.",
                    "org.eclipse.jetty.",
                    "io.undertow.",
                    "org.hibernate.",
                    "org.junit.",
                    "org.gradle.",
                    "worker.org.gradle."
            )));

    private static final CompactStackConfig DEFAULTS = builder().build();

    private final Set<String> collapsedPrefixes;
    private final int maxAppFramesPerCause;
    private final int maxCauseDepth;
    private final boolean rootCauseFirst;
    private final boolean includeLineNumbers;

    private CompactStackConfig(
            Set<String> collapsedPrefixes,
            int maxAppFramesPerCause,
            int maxCauseDepth,
            boolean rootCauseFirst,
            boolean includeLineNumbers) {
        this.collapsedPrefixes = collapsedPrefixes;
        this.maxAppFramesPerCause = maxAppFramesPerCause;
        this.maxCauseDepth = maxCauseDepth;
        this.rootCauseFirst = rootCauseFirst;
        this.includeLineNumbers = includeLineNumbers;
    }

    public static CompactStackConfig defaults() {
        return DEFAULTS;
    }

    public static Builder builder() {
        return new Builder();
    }

    public Set<String> collapsedPrefixes() {
        return collapsedPrefixes;
    }

    public int maxAppFramesPerCause() {
        return maxAppFramesPerCause;
    }

    public int maxCauseDepth() {
        return maxCauseDepth;
    }

    public boolean rootCauseFirst() {
        return rootCauseFirst;
    }

    public boolean includeLineNumbers() {
        return includeLineNumbers;
    }

    public static final class Builder {
        private Set<String> collapsedPrefixes = new LinkedHashSet<>(DEFAULT_COLLAPSED_PREFIXES);
        private int maxAppFramesPerCause = 8;
        private int maxCauseDepth = 10;
        private boolean rootCauseFirst = true;
        private boolean includeLineNumbers = true;

        private Builder() {
        }

        public Builder collapsedPrefixes(Set<String> prefixes) {
            Objects.requireNonNull(prefixes, "prefixes must not be null");
            this.collapsedPrefixes = new LinkedHashSet<>(prefixes);
            return this;
        }

        public Builder addCollapsedPrefix(String prefix) {
            if (prefix == null || prefix.isBlank()) {
                throw new IllegalArgumentException("prefix must not be null or blank");
            }
            this.collapsedPrefixes.add(prefix);
            return this;
        }

        public Builder maxAppFramesPerCause(int maxAppFramesPerCause) {
            if (maxAppFramesPerCause <= 0) {
                throw new IllegalArgumentException("maxAppFramesPerCause must be > 0");
            }
            this.maxAppFramesPerCause = maxAppFramesPerCause;
            return this;
        }

        public Builder maxCauseDepth(int maxCauseDepth) {
            if (maxCauseDepth <= 0) {
                throw new IllegalArgumentException("maxCauseDepth must be > 0");
            }
            this.maxCauseDepth = maxCauseDepth;
            return this;
        }

        public Builder rootCauseFirst(boolean rootCauseFirst) {
            this.rootCauseFirst = rootCauseFirst;
            return this;
        }

        public Builder includeLineNumbers(boolean includeLineNumbers) {
            this.includeLineNumbers = includeLineNumbers;
            return this;
        }

        public CompactStackConfig build() {
            return new CompactStackConfig(
                    Collections.unmodifiableSet(new LinkedHashSet<>(collapsedPrefixes)),
                    maxAppFramesPerCause,
                    maxCauseDepth,
                    rootCauseFirst,
                    includeLineNumbers
            );
        }
    }
}
