package com.msp.net.doh;

import java.util.Objects;

/**
 * DNS Question section entry (QNAME, QTYPE, QCLASS).
 */
public record DnsQuestion(
        String name,
        int type,
        int qclass
) {
    public static final int CLASS_IN = 1;

    public DnsQuestion {
        Objects.requireNonNull(name, "name must not be null");
        if (type < 0 || type > 0xFFFF) {
            throw new IllegalArgumentException("type must be uint16: " + type);
        }
        if (qclass < 0 || qclass > 0xFFFF) {
            throw new IllegalArgumentException("qclass must be uint16: " + qclass);
        }
    }
}
