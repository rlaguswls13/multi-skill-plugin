package com.msp.test.jsonsnapshot;

/**
 * Structured difference entry detected between expected and actual JSON snapshots.
 */
public record SnapshotDiff(
        String path,
        DiffType type,
        String expected,
        String actual
) {

    public enum DiffType {
        MISSING,
        EXTRA,
        VALUE_MISMATCH,
        TYPE_MISMATCH
    }

    @Override
    public String toString() {
        return switch (type) {
            case MISSING -> path + " [MISSING]: expected=" + expected + ", actual=<absent>";
            case EXTRA -> path + " [EXTRA]: expected=<absent>, actual=" + actual;
            case VALUE_MISMATCH -> path + " [VALUE_MISMATCH]: expected=" + expected + ", actual=" + actual;
            case TYPE_MISMATCH -> path + " [TYPE_MISMATCH]: expected=" + expected + ", actual=" + actual;
        };
    }
}
