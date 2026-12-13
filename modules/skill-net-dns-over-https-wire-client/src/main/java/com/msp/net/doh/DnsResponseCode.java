package com.msp.net.doh;

/**
 * DNS header response codes (RCODE, RFC 1035 §4.1.1).
 */
public enum DnsResponseCode {
    NOERROR(0),
    FORMERR(1),
    SERVFAIL(2),
    NXDOMAIN(3),
    NOTIMP(4),
    REFUSED(5),
    UNKNOWN(-1);

    private final int code;

    DnsResponseCode(int code) {
        this.code = code;
    }

    public int code() {
        return code;
    }

    public static DnsResponseCode fromCode(int code) {
        for (DnsResponseCode rc : values()) {
            if (rc.code == code) {
                return rc;
            }
        }
        return UNKNOWN;
    }
}
