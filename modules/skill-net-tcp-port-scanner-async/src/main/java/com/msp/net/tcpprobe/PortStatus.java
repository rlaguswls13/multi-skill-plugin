package com.msp.net.tcpprobe;

/**
 * Reachability outcome of a single TCP port probe.
 */
public enum PortStatus {
    OPEN,
    CLOSED,
    TIMEOUT,
    ERROR
}
