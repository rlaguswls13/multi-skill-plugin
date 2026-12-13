package com.msp.obs.stackcompact;

import java.util.List;

/**
 * Compacted stacktrace containing root cause metadata, ordered cause chain, and formatted renderers.
 */
public record CompactedStackTrace(
        CompactedCause rootCause,
        List<CompactedCause> causeChain,
        boolean rootCauseFirst,
        int totalFrameworkFramesOmitted
) {
    public CompactedStackTrace {
        causeChain = List.copyOf(causeChain);
    }

    public String toMultiLine() {
        StringBuilder sb = new StringBuilder(256);
        for (int i = 0; i < causeChain.size(); i++) {
            CompactedCause cause = causeChain.get(i);
            if (i > 0) {
                sb.append('\n');
                sb.append(rootCauseFirst ? "Wrapped by: " : "Caused by: ");
            } else if (rootCauseFirst && causeChain.size() > 1) {
                sb.append("Root cause: ");
            }
            sb.append(cause.header());
            for (String line : cause.renderedFrames()) {
                sb.append("\n\t").append(line);
            }
            if (cause.truncatedAppFrames() > 0) {
                sb.append("\n\t[... ").append(cause.truncatedAppFrames()).append(" additional app frames truncated]");
            }
        }
        return sb.toString();
    }

    public String toSingleLine() {
        StringBuilder sb = new StringBuilder(192);
        for (int i = 0; i < causeChain.size(); i++) {
            CompactedCause cause = causeChain.get(i);
            if (i > 0) {
                sb.append(rootCauseFirst ? " | WrappedBy: " : " | CausedBy: ");
            } else if (rootCauseFirst && causeChain.size() > 1) {
                sb.append("RootCause: ");
            }
            sb.append(cause.header());
            if (!cause.appFrames().isEmpty()) {
                sb.append(" @ ").append(String.join(" <- ", cause.appFrames()));
            }
            if (cause.omittedFrameworkFrames() > 0) {
                sb.append(" [omitted=").append(cause.omittedFrameworkFrames()).append(']');
            }
        }
        return sb.toString();
    }
}
