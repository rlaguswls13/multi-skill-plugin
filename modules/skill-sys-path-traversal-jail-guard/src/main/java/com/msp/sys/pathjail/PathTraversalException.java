package com.msp.sys.pathjail;

/**
 * Thrown when a requested path attempts to escape the configured jail root directory
 * or contains forbidden traversal patterns (e.g. NUL bytes, absolute paths, {@code ..} escape, symlink escape).
 */
public final class PathTraversalException extends SecurityException {

    private final String reason;
    private final String requestedPath;

    public PathTraversalException(String reason, String requestedPath, String message) {
        super(message);
        this.reason = reason;
        this.requestedPath = requestedPath;
    }

    public String reason() {
        return reason;
    }

    public String requestedPath() {
        return requestedPath;
    }
}
