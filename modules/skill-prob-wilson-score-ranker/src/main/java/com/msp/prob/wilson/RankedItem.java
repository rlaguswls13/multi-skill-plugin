package com.msp.prob.wilson;

import java.util.Objects;

/**
 * An item paired with its computed {@link WilsonInterval}.
 *
 * @param item     the ranked item
 * @param interval computed Wilson confidence interval
 * @param <T>      item type
 */
public record RankedItem<T>(T item, WilsonInterval interval) {

    public RankedItem {
        Objects.requireNonNull(item, "item must not be null");
        Objects.requireNonNull(interval, "interval must not be null");
    }
}
