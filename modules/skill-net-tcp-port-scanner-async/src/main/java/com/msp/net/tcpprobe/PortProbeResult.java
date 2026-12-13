package com.msp.net.tcpprobe;

import java.util.Objects;

/**
 * Result of probing a single TCP port on a target host.
 */
public record PortProbeResult(
        String host,
        int port,
        PortStatus status,
        long latencyMillis,
        String errorMessage
) {
    public PortProbeResult {
        Objects.requireNonNull(host, "host must not be null");
        Objects.requireNonNull(status, "status must not be null");
        if (port < 1 || port > 65535) {
            throw new IllegalArgumentException("port must be between 1 and 65535: " + port);
        }
        if (latencyMillis < 0) {
            throw new IllegalArgumentException("latencyMillis must be non-negative: " + latencyMillis);
        }
    }

    public boolean isOpen() {
        return status == PortStatus.OPEN;
    }
}
