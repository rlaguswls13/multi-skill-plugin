package com.msp.net.tcpprobe;

import java.util.List;
import java.util.Objects;

/**
 * Aggregated result of scanning one or more TCP ports on a target host.
 */
public record TcpPortScanReport(
        String host,
        List<PortProbeResult> results,
        long totalDurationMillis
) {
    public TcpPortScanReport {
        Objects.requireNonNull(host, "host must not be null");
        Objects.requireNonNull(results, "results must not be null");
        results = List.copyOf(results);
        if (totalDurationMillis < 0) {
            throw new IllegalArgumentException("totalDurationMillis must be non-negative: " + totalDurationMillis);
        }
    }

    public List<Integer> openPorts() {
        return results.stream()
                .filter(PortProbeResult::isOpen)
                .map(PortProbeResult::port)
                .toList();
    }

    public List<Integer> closedPorts() {
        return results.stream()
                .filter(r -> r.status() == PortStatus.CLOSED)
                .map(PortProbeResult::port)
                .toList();
    }

    public List<Integer> timedOutPorts() {
        return results.stream()
                .filter(r -> r.status() == PortStatus.TIMEOUT)
                .map(PortProbeResult::port)
                .toList();
    }

    public int openCount() {
        return (int) results.stream().filter(PortProbeResult::isOpen).count();
    }
}
