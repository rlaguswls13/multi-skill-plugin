package com.msp.fmt.jsonbombguard;

/**
 * Thrown by {@link JsonBombGuard#guardAndParse} when a JSON payload violates any configured
 * {@link BombGuardPolicy} limit or is syntactically malformed.
 */
public final class JsonBombViolationException extends RuntimeException {

    private final GuardReport report;

    public JsonBombViolationException(GuardReport report) {
        super(buildMessage(report));
        this.report = report;
    }

    public GuardReport report() {
        return report;
    }

    public ViolationType primaryViolation() {
        return report.violations().isEmpty() ? null : report.violations().get(0).type();
    }

    private static String buildMessage(GuardReport report) {
        if (report.violations().isEmpty()) {
            return "JSON bomb guard violation";
        }
        GuardViolation first = report.violations().get(0);
        return first.type() + ": " + first.message()
                + " (line " + first.line() + ", col " + first.column() + ")";
    }
}
