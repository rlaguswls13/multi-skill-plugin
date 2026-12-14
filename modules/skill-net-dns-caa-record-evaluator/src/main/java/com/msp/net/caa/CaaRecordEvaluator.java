package com.msp.net.caa;

import java.util.List;
import java.util.Locale;
import java.util.Objects;

/**
 * RFC 8659 DNS CAA record parser and Certificate Authority issuance evaluator (Pure Java 21).
 */
public final class CaaRecordEvaluator {

    public record CaaRecord(int flags, String tag, String value) {
        public CaaRecord {
            if (flags < 0 || flags > 255) throw new IllegalArgumentException("CAA flags must be 0..255");
            Objects.requireNonNull(tag, "tag");
            Objects.requireNonNull(value, "value");
            tag = tag.toLowerCase(Locale.ROOT);
        }

        public boolean isCritical() {
            return (flags & 0x80) != 0;
        }

        public String issuerDomain() {
            int semi = value.indexOf(';');
            return (semi >= 0 ? value.substring(0, semi) : value).trim().toLowerCase(Locale.ROOT);
        }
    }

    private CaaRecordEvaluator() {
    }

    public static CaaRecord parse(String recordText) {
        Objects.requireNonNull(recordText, "recordText");
        String[] parts = recordText.trim().split("\\s+", 3);
        if (parts.length < 3) {
            throw new IllegalArgumentException("Invalid CAA record: " + recordText);
        }
        int flags = Integer.parseInt(parts[0]);
        String tag = parts[1].toLowerCase(Locale.ROOT);
        String rawVal = parts[2].trim();
        if (rawVal.length() >= 2 && rawVal.startsWith("\"") && rawVal.endsWith("\"")) {
            rawVal = rawVal.substring(1, rawVal.length() - 1);
        }
        return new CaaRecord(flags, tag, rawVal);
    }

    /**
     * Evaluates whether {@code caDomain} is authorized to issue a standard or wildcard certificate.
     */
    public static boolean isAuthorized(List<CaaRecord> records, String caDomain, boolean wildcard) {
        Objects.requireNonNull(records, "records");
        Objects.requireNonNull(caDomain, "caDomain");
        String normCa = caDomain.trim().toLowerCase(Locale.ROOT);

        // Unknown critical tag must deny issuance per RFC 8659
        for (CaaRecord r : records) {
            if (r.isCritical() && !r.tag().equals("issue") && !r.tag().equals("issuewild") && !r.tag().equals("iodef")) {
                return false;
            }
        }

        List<CaaRecord> issueWild = records.stream().filter(r -> r.tag().equals("issuewild")).toList();
        List<CaaRecord> issue = records.stream().filter(r -> r.tag().equals("issue")).toList();

        List<CaaRecord> effective = (wildcard && !issueWild.isEmpty()) ? issueWild : issue;
        if (effective.isEmpty()) {
            return true; // No constraining issue/issuewild CAA records
        }
        for (CaaRecord r : effective) {
            String issuer = r.issuerDomain();
            if (issuer.equals(normCa)) {
                return true;
            }
        }
        return false;
    }

    public static List<String> iodefTargets(List<CaaRecord> records) {
        return records.stream().filter(r -> r.tag().equals("iodef")).map(CaaRecord::value).toList();
    }
}
