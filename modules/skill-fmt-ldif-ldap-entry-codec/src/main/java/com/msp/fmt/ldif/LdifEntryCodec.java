package com.msp.fmt.ldif;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Base64;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * Pure Java 21 RFC 2849 LDIF (LDAP Data Interchange Format) parser and writer
 * supporting line unfolding, multi-valued attributes, and Base64-encoded ({@code ::}) values.
 */
public final class LdifEntryCodec {

    public record LdifEntry(String dn, Map<String, List<String>> attributes) {
        public LdifEntry {
            Objects.requireNonNull(dn, "dn");
            Map<String, List<String>> copy = new LinkedHashMap<>();
            attributes.forEach((k, v) -> copy.put(k, List.copyOf(v)));
            attributes = Map.copyOf(copy);
        }
    }

    private LdifEntryCodec() {}

    public static List<LdifEntry> parse(String ldif) {
        Objects.requireNonNull(ldif, "ldif");
        String unfolded = ldif.replaceAll("\\r?\\n ", "");
        List<LdifEntry> entries = new ArrayList<>();
        String currentDn = null;
        Map<String, List<String>> attrs = new LinkedHashMap<>();

        for (String line : unfolded.split("\\r?\\n")) {
            if (line.startsWith("#")) continue;
            if (line.isBlank()) {
                if (currentDn != null) {
                    entries.add(new LdifEntry(currentDn, attrs));
                    currentDn = null;
                    attrs = new LinkedHashMap<>();
                }
                continue;
            }
            int colon = line.indexOf(':');
            if (colon <= 0) continue;
            String key = line.substring(0, colon).trim();
            String val;
            if (colon + 1 < line.length() && line.charAt(colon + 1) == ':') {
                String b64 = line.substring(colon + 2).trim();
                val = new String(Base64.getDecoder().decode(b64), StandardCharsets.UTF_8);
            } else {
                val = line.substring(colon + 1).trim();
            }
            if (key.equalsIgnoreCase("version") && currentDn == null) continue;
            if (key.equalsIgnoreCase("dn")) {
                currentDn = val;
            } else {
                attrs.computeIfAbsent(key, k -> new ArrayList<>()).add(val);
            }
        }
        if (currentDn != null) {
            entries.add(new LdifEntry(currentDn, attrs));
        }
        return entries;
    }

    public static String encode(List<LdifEntry> entries) {
        Objects.requireNonNull(entries, "entries");
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < entries.size(); i++) {
            if (i > 0) sb.append('\n');
            LdifEntry e = entries.get(i);
            writeAttr(sb, "dn", e.dn());
            for (Map.Entry<String, List<String>> attr : e.attributes().entrySet()) {
                for (String v : attr.getValue()) {
                    writeAttr(sb, attr.getKey(), v);
                }
            }
        }
        return sb.toString();
    }

    private static void writeAttr(StringBuilder sb, String key, String val) {
        if (isSafeAscii(val)) {
            sb.append(key).append(": ").append(val).append('\n');
        } else {
            sb.append(key).append(":: ")
              .append(Base64.getEncoder().encodeToString(val.getBytes(StandardCharsets.UTF_8)))
              .append('\n');
        }
    }

    private static boolean isSafeAscii(String s) {
        if (s.isEmpty()) return true;
        char first = s.charAt(0);
        if (first == ' ' || first == ':' || first == '<') return false;
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            if (c < 0x20 || c > 0x7E) return false;
        }
        return true;
    }
}
