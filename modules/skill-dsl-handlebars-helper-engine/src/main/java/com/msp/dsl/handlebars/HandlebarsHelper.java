package com.msp.dsl.handlebars;

import java.util.List;

/**
 * Custom Handlebars inline or block helper function.
 */
@FunctionalInterface
public interface HandlebarsHelper {

    /**
     * Applies this helper with evaluated positional arguments and block/hash options.
     *
     * @param args    evaluated positional arguments
     * @param options hash parameters and block body renderers ({@code fn}/{@code inverse})
     * @return rendered value (return {@link SafeString} to bypass HTML escaping)
     */
    Object apply(List<Object> args, HelperOptions options);
}
