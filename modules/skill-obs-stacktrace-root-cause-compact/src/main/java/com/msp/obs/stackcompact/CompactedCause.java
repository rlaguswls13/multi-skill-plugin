package com.msp.obs.stackcompact;

import java.util.List;

/**
 * Compacted representation of a single exception in a cause chain.
 */
public record CompactedCause(
        String exceptionClass,
        String message,
        List<String> renderedFrames,
        List<String> appFrames,
        int omittedFrameworkFrames,
        int truncatedAppFrames
) {
    public CompactedCause {
        renderedFrames = List.copyOf(renderedFrames);
        appFrames = List.copyOf(appFrames);
    }

    public String header() {
        return message == null || message.isEmpty()
                ? exceptionClass
                : exceptionClass + ": " + message;
    }
}
