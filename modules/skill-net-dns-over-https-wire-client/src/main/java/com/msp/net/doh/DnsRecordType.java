package com.msp.net.doh;

/**
 * Common DNS resource record types (RFC 1035, RFC 3596, RFC 2782, RFC 8659).
 */
public enum DnsRecordType {
    A(1),
    NS(2),
    CNAME(5),
    SOA(6),
    PTR(12),
    MX(15),
    TXT(16),
    AAAA(28),
    SRV(33),
    ANY(255),
    CAA(257);

    private final int code;

    DnsRecordType(int code) {
        this.code = code;
    }

    public int code() {
        return code;
    }

    public static DnsRecordType fromCode(int code) {
        for (DnsRecordType type : values()) {
            if (type.code == code) {
                return type;
            }
        }
        throw new IllegalArgumentException("Unsupported DNS record type code: " + code);
    }
}
