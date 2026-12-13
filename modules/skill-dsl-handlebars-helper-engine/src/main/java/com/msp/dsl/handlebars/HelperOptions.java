package com.msp.dsl.handlebars;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.function.Function;

/**
 * Execution context passed to inline and block {@link HandlebarsHelper} implementations.
 */
public final class HelperOptions {

    private final Object context;
    private final Map<String, Object> hash;
    private final Function<Object, String> fnRenderer;
    private final Function<Object, String> inverseRenderer;

    HelperOptions(
            Object context,
            Map<String, Object> hash,
            Function<Object, String> fnRenderer,
            Function<Object, String> inverseRenderer) {
        this.context = context;
        this.hash = Collections.unmodifiableMap(new LinkedHashMap<>(hash));
        this.fnRenderer = fnRenderer;
        this.inverseRenderer = inverseRenderer;
    }

    /** Current scope context object. */
    public Object context() {
        return context;
    }

    /** Named hash arguments passed to the helper (e.g. {@code {{fmt x sep=","}}}). */
    public Map<String, Object> hash() {
        return hash;
    }

    /** Convenience lookup for a named hash argument. */
    public Object hash(String key) {
        return hash.get(key);
    }

    /** Renders the primary block body using the current context. */
    public String fn() {
        return fn(context);
    }

    /** Renders the primary block body using a custom child context. */
    public String fn(Object customContext) {
        return fnRenderer == null ? "" : fnRenderer.apply(customContext);
    }

    /** Renders the {@code {{else}}} block body using the current context. */
    public String inverse() {
        return inverse(context);
    }

    /** Renders the {@code {{else}}} block body using a custom child context. */
    public String inverse(Object customContext) {
        return inverseRenderer == null ? "" : inverseRenderer.apply(customContext);
    }
}
