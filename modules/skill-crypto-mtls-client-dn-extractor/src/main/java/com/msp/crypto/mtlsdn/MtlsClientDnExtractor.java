package com.msp.crypto.mtlsdn;

import javax.naming.InvalidNameException;
import javax.naming.ldap.LdapName;
import javax.naming.ldap.Rdn;
import java.security.cert.X509Certificate;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;

/**
 * Extracts structured DN/CN/OU/O/C/EMAIL attributes from mTLS X.509 certificates or RFC 2253 DN strings.
 */
public final class MtlsClientDnExtractor {

    public record ClientIdentity(
            String fullDn,
            Optional<String> commonName,
            List<String> organizationalUnits,
            Optional<String> organization,
            Optional<String> country,
            Map<String, List<String>> allAttributes
    ) {
    }

    private MtlsClientDnExtractor() {
    }

    public static ClientIdentity extract(X509Certificate certificate) {
        Objects.requireNonNull(certificate, "certificate must not be null");
        return parseDn(certificate.getSubjectX500Principal().getName());
    }

    public static ClientIdentity parseDn(String rfc2253Dn) {
        Objects.requireNonNull(rfc2253Dn, "rfc2253Dn must not be null");
        try {
            LdapName ldapName = new LdapName(rfc2253Dn);
            Map<String, List<String>> attrs = new LinkedHashMap<>();
            List<Rdn> rdns = new ArrayList<>(ldapName.getRdns());
            Collections.reverse(rdns); // RFC 2253 prints most-specific first
            for (Rdn rdn : rdns) {
                var namingEnum = rdn.toAttributes().getAll();
                while (namingEnum.hasMore()) {
                    var attr = namingEnum.next();
                    String key = attr.getID().toUpperCase(Locale.ROOT);
                    for (int i = 0; i < attr.size(); i++) {
                        attrs.computeIfAbsent(key, k -> new ArrayList<>()).add(String.valueOf(attr.get(i)));
                    }
                }
            }
            Map<String, List<String>> frozen = new LinkedHashMap<>();
            attrs.forEach((k, v) -> frozen.put(k, List.copyOf(v)));
            return new ClientIdentity(
                    rfc2253Dn,
                    firstOf(frozen, "CN"),
                    frozen.getOrDefault("OU", List.of()),
                    firstOf(frozen, "O"),
                    firstOf(frozen, "C"),
                    Collections.unmodifiableMap(frozen)
            );
        } catch (javax.naming.NamingException e) {
            throw new IllegalArgumentException("Invalid RFC 2253 DN: " + rfc2253Dn, e);
        }
    }

    private static Optional<String> firstOf(Map<String, List<String>> map, String key) {
        List<String> vals = map.get(key);
        return (vals == null || vals.isEmpty()) ? Optional.empty() : Optional.of(vals.get(0));
    }
}
