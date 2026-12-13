package com.msp.net.doh;

import java.util.Arrays;
import java.util.Objects;

/**
 * DNS Resource Record (NAME, TYPE, CLASS, TTL, RDATA + human-readable decoded representation).
 */
public record DnsResourceRecord(
        String name,
        int type,
        int rclass,
        long ttl,
        byte[] rdata,
        String data
) {
    public DnsResourceRecord {
        Objects.requireNonNull(name, "name must not be null");
        Objects.requireNonNull(rdata, "rdata must not be null");
        Objects.requireNonNull(data, "data must not be null");
        rdata = rdata.clone();
    }

    @Override
    public byte[] rdata() {
        return rdata.clone();
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof DnsResourceRecord that)) return false;
        return type == that.type
                && rclass == that.rclass
                && ttl == that.ttl
                && name.equals(that.name)
                && Arrays.equals(rdata, that.rdata)
                && data.equals(that.data);
    }

    @Override
    public int hashCode() {
        int result = Objects.hash(name, type, rclass, ttl, data);
        result = 31 * result + Arrays.hashCode(rdata);
        return result;
    }
}
