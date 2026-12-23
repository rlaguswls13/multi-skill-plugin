package com.msp.crypto.oidreg;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;

/**
 * Pure Java 21 bidirectional ASN.1 OID registry resolving standard crypto and X.509 identifiers.
 */
public final class Asn1OidRegistryResolver {

    private static final Map<String, String> OID_TO_NAME;
    private static final Map<String, String> NAME_TO_OID;

    static {
        Map<String, String> map = new LinkedHashMap<>();
        map.put("1.2.840.113549.1.1.1", "RSA");
        map.put("1.2.840.113549.1.1.11", "SHA256withRSA");
        map.put("1.2.840.113549.1.1.12", "SHA384withRSA");
        map.put("1.2.840.113549.1.1.13", "SHA512withRSA");
        map.put("1.2.840.10045.2.1", "EC");
        map.put("1.2.840.10045.3.1.7", "secp256r1");
        map.put("1.3.132.0.34", "secp384r1");
        map.put("1.3.132.0.35", "secp521r1");
        map.put("1.2.840.10045.4.3.2", "SHA256withECDSA");
        map.put("1.2.840.10045.4.3.3", "SHA384withECDSA");
        map.put("1.3.101.112", "Ed25519");
        map.put("1.3.101.110", "X25519");
        map.put("2.16.840.1.101.3.4.2.1", "SHA-256");
        map.put("2.16.840.1.101.3.4.2.2", "SHA-384");
        map.put("2.16.840.1.101.3.4.2.3", "SHA-512");
        map.put("2.16.840.1.101.3.4.1.6", "AES-128-GCM");
        map.put("2.16.840.1.101.3.4.1.46", "AES-256-GCM");
        map.put("2.5.4.3", "CN");
        map.put("2.5.4.6", "C");
        map.put("2.5.4.10", "O");
        map.put("2.5.4.11", "OU");
        map.put("2.5.29.17", "subjectAltName");
        map.put("2.5.29.19", "basicConstraints");
        OID_TO_NAME = Collections.unmodifiableMap(map);

        Map<String, String> rev = new LinkedHashMap<>();
        map.forEach((oid, name) -> rev.put(name.toUpperCase(Locale.ROOT), oid));
        NAME_TO_OID = Collections.unmodifiableMap(rev);
    }

    private Asn1OidRegistryResolver() {
    }

    public static Optional<String> resolveName(String oid) {
        Objects.requireNonNull(oid, "oid must not be null");
        return Optional.ofNullable(OID_TO_NAME.get(oid.trim()));
    }

    public static Optional<String> resolveOid(String name) {
        Objects.requireNonNull(name, "name must not be null");
        return Optional.ofNullable(NAME_TO_OID.get(name.trim().toUpperCase(Locale.ROOT)));
    }

    public static boolean isValidOidSyntax(String oid) {
        if (oid == null || oid.isBlank()) {
            return false;
        }
        return oid.trim().matches("^[0-2](\\.[0-9]+)+$");
    }

    public static int size() {
        return OID_TO_NAME.size();
    }
}
