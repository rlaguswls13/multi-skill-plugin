package com.msp.val.ldapescape;

import java.util.Objects;

/**
 * Pure Java 21 RFC 4515 LDAP search filter and RFC 4514 DN value injection escaper.
 */
public final class LdapFilterDnEscaper {

    private LdapFilterDnEscaper() {
    }

    /** RFC 4515 LDAP Search Filter escaping for *, (, ), \, and NUL. */
    public static String escapeFilterValue(String raw) {
        Objects.requireNonNull(raw, "raw must not be null");
        StringBuilder sb = new StringBuilder(raw.length() + 8);
        for (int i = 0; i < raw.length(); i++) {
            char c = raw.charAt(i);
            switch (c) {
                case '\\' -> sb.append("\\5c");
                case '*' -> sb.append("\\2a");
                case '(' -> sb.append("\\28");
                case ')' -> sb.append("\\29");
                case '\0' -> sb.append("\\00");
                default -> sb.append(c);
            }
        }
        return sb.toString();
    }

    /** RFC 4514 Distinguished Name (DN) attribute value escaping. */
    public static String escapeDnValue(String raw) {
        Objects.requireNonNull(raw, "raw must not be null");
        if (raw.isEmpty()) {
            return "";
        }
        StringBuilder sb = new StringBuilder(raw.length() + 8);
        for (int i = 0; i < raw.length(); i++) {
            char c = raw.charAt(i);
            boolean isLeadingSpecial = (i == 0 && (c == ' ' || c == '#'));
            boolean isTrailingSpace = (i == raw.length() - 1 && c == ' ');
            if (isLeadingSpecial || isTrailingSpace
                    || c == ',' || c == '+' || c == '"' || c == '\\'
                    || c == '<' || c == '>' || c == ';') {
                sb.append('\\').append(c);
            } else if (c == '\0') {
                sb.append("\\00");
            } else {
                sb.append(c);
            }
        }
        return sb.toString();
    }
}
