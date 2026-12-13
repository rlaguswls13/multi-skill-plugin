package com.msp.fmt.jsondeepmerge;

/**
 * Strategy controlling how two JSON arrays (Java {@link java.util.List}) are merged
 * when both the base document and override document contain a list at the same path.
 */
public enum ArrayMergeStrategy {
    /** Override array replaces base array entirely. */
    REPLACE,
    /** Override array elements are appended after base array elements. */
    CONCAT,
    /** Distinct union preserving first-seen order across base then override elements. */
    UNION_DISTINCT,
    /** Pairwise merge by index: maps at the same index are deep-merged; other elements are overridden. */
    MERGE_BY_INDEX
}
