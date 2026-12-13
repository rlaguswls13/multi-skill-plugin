package com.msp.dsl.jinja;

import java.util.List;

/**
 * Custom Jinja pipe filter function (e.g., {@code {{ value | myFilter('arg') }}}).
 */
@FunctionalInterface
public interface JinjaFilter {

    /**
     * Transforms {@code value} using optional evaluated filter {@code args}.
     */
    Object apply(Object value, List<Object> args);
}
