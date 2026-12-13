package com.msp.fmt.jsondupkey;

/**
 * Thrown by {@link JsonDuplicateKeyDetector#assertNoDuplicates(String)} when one or more
 * duplicate keys are found in a JSON document.
 */
public final class DuplicateKeyDetectedException extends RuntimeException {

    private final DuplicateKeyReport report;

    public DuplicateKeyDetectedException(DuplicateKeyReport report) {
        super(buildMessage(report));
        this.report = report;
    }

    public DuplicateKeyReport report() {
        return report;
    }

    private static String buildMessage(DuplicateKeyReport report) {
        DuplicateKeyFinding first = report.findings().get(0);
        return "Detected " + report.findings().size()
                + " duplicate JSON key(s); first at " + first.jsonPointer()
                + " (line " + first.duplicateLine() + ", col " + first.duplicateColumn() + ")";
    }
}
