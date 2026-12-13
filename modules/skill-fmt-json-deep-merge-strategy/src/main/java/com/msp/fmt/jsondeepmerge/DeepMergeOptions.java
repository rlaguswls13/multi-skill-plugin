package com.msp.fmt.jsondeepmerge;

import java.util.Objects;

/**
 * Configuration options for {@link JsonDeepMerger}.
 */
public record DeepMergeOptions(ArrayMergeStrategy arrayStrategy, NullHandling nullHandling) {

    public DeepMergeOptions {
        Objects.requireNonNull(arrayStrategy, "arrayStrategy must not be null");
        Objects.requireNonNull(nullHandling, "nullHandling must not be null");
    }

    public static DeepMergeOptions defaults() {
        return new DeepMergeOptions(ArrayMergeStrategy.REPLACE, NullHandling.OVERWRITE);
    }

    public static DeepMergeOptions of(ArrayMergeStrategy arrayStrategy, NullHandling nullHandling) {
        return new DeepMergeOptions(arrayStrategy, nullHandling);
    }

    public DeepMergeOptions withArrayStrategy(ArrayMergeStrategy strategy) {
        return new DeepMergeOptions(strategy, this.nullHandling);
    }

    public DeepMergeOptions withNullHandling(NullHandling handling) {
        return new DeepMergeOptions(this.arrayStrategy, handling);
    }
}
