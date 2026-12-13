package com.msp.obs.stackcompact;

import java.util.ArrayList;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Objects;
import java.util.Set;

/**
 * Extracts the exception cause chain, collapses consecutive framework frames into
 * {@code [... N framework frames omitted]}, and produces root-cause-first compact summaries.
 */
public final class StackTraceRootCauseCompactor {

    private StackTraceRootCauseCompactor() {
    }

    public static CompactedStackTrace compact(Throwable throwable) {
        return compact(throwable, CompactStackConfig.defaults());
    }

    public static CompactedStackTrace compact(Throwable throwable, CompactStackConfig config) {
        Objects.requireNonNull(throwable, "throwable must not be null");
        Objects.requireNonNull(config, "config must not be null");

        List<Throwable> rawChain = extractChain(throwable, config.maxCauseDepth());
        List<CompactedCause> compactedOuterFirst = new ArrayList<>(rawChain.size());
        int totalOmitted = 0;
        for (Throwable t : rawChain) {
            CompactedCause cause = compactSingle(t, config);
            compactedOuterFirst.add(cause);
            totalOmitted += cause.omittedFrameworkFrames();
        }

        CompactedCause rootCause = compactedOuterFirst.get(compactedOuterFirst.size() - 1);
        List<CompactedCause> ordered = new ArrayList<>(compactedOuterFirst);
        if (config.rootCauseFirst()) {
            Collections.reverse(ordered);
        }
        return new CompactedStackTrace(rootCause, ordered, config.rootCauseFirst(), totalOmitted);
    }

    public static String formatMultiLine(Throwable throwable) {
        return compact(throwable).toMultiLine();
    }

    public static String formatMultiLine(Throwable throwable, CompactStackConfig config) {
        return compact(throwable, config).toMultiLine();
    }

    public static String formatSingleLine(Throwable throwable) {
        return compact(throwable).toSingleLine();
    }

    public static String formatSingleLine(Throwable throwable, CompactStackConfig config) {
        return compact(throwable, config).toSingleLine();
    }

    private static List<Throwable> extractChain(Throwable throwable, int maxDepth) {
        List<Throwable> chain = new ArrayList<>();
        Set<Throwable> visited = Collections.newSetFromMap(new IdentityHashMap<>());
        Throwable current = throwable;
        while (current != null && chain.size() < maxDepth && visited.add(current)) {
            chain.add(current);
            current = current.getCause();
        }
        return chain;
    }

    private static CompactedCause compactSingle(Throwable throwable, CompactStackConfig config) {
        StackTraceElement[] frames = throwable.getStackTrace();
        List<String> rendered = new ArrayList<>();
        List<String> appFrames = new ArrayList<>();
        int consecutiveFramework = 0;
        int totalOmittedFramework = 0;
        int truncatedApp = 0;

        for (StackTraceElement frame : frames) {
            if (isFrameworkFrame(frame, config.collapsedPrefixes())) {
                consecutiveFramework++;
                totalOmittedFramework++;
            } else {
                if (consecutiveFramework > 0) {
                    rendered.add(formatOmittedMarker(consecutiveFramework));
                    consecutiveFramework = 0;
                }
                if (appFrames.size() < config.maxAppFramesPerCause()) {
                    String formatted = formatFrame(frame, config.includeLineNumbers());
                    appFrames.add(formatted);
                    rendered.add("at " + formatted);
                } else {
                    truncatedApp++;
                }
            }
        }
        if (consecutiveFramework > 0) {
            rendered.add(formatOmittedMarker(consecutiveFramework));
        }

        return new CompactedCause(
                throwable.getClass().getName(),
                throwable.getMessage(),
                rendered,
                appFrames,
                totalOmittedFramework,
                truncatedApp
        );
    }

    private static boolean isFrameworkFrame(StackTraceElement frame, Set<String> prefixes) {
        String className = frame.getClassName();
        for (String prefix : prefixes) {
            if (className.startsWith(prefix)) {
                return true;
            }
        }
        return false;
    }

    private static String formatOmittedMarker(int count) {
        return "[... " + count + " framework " + (count == 1 ? "frame" : "frames") + " omitted]";
    }

    private static String formatFrame(StackTraceElement frame, boolean includeLineNumbers) {
        StringBuilder sb = new StringBuilder(64);
        sb.append(frame.getClassName()).append('.').append(frame.getMethodName());
        if (includeLineNumbers) {
            sb.append('(');
            if (frame.isNativeMethod()) {
                sb.append("Native Method");
            } else if (frame.getFileName() != null) {
                sb.append(frame.getFileName());
                if (frame.getLineNumber() >= 0) {
                    sb.append(':').append(frame.getLineNumber());
                }
            } else {
                sb.append("Unknown Source");
            }
            sb.append(')');
        }
        return sb.toString();
    }
}
