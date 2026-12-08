package com.msp.http.traceparent;

import java.util.Objects;

/**
 * Combined W3C Trace Context carrier holding {@link TraceParent} and {@link TraceState}.
 */
public record TraceContext(
        TraceParent traceParent,
        TraceState traceState
) {
    public TraceContext {
        Objects.requireNonNull(traceParent, "traceParent");
        traceState = traceState == null ? TraceState.empty() : traceState;
    }

    public static TraceContext parse(String traceParentHeader, String traceStateHeader) {
        return new TraceContext(
                TraceParent.parse(traceParentHeader),
                TraceState.parse(traceStateHeader)
        );
    }

    public static TraceContext startNew(boolean sampled) {
        return new TraceContext(TraceParent.generate(sampled), TraceState.empty());
    }

    public TraceContext createChild() {
        return new TraceContext(traceParent.createChild(), traceState);
    }

    public TraceContext withState(String key, String value) {
        return new TraceContext(traceParent, traceState.put(key, value));
    }
}
