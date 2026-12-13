package com.msp.net.spf;

import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Pure Java 21 RFC 7208 SPF (Sender Policy Framework) TXT record parser,
 * 10-DNS-lookup limit validator, and macro expander.
 */
public final class SpfRecordParser {

    public static final int MAX_DNS_LOOKUPS = 10;

    private static final Pattern MODIFIER_PATTERN = Pattern.compile("^([a-zA-Z][a-zA-Z0-9_.-]*)=(.*)$");
    private static final Pattern IPV4_PATTERN = Pattern.compile(
            "^(25[0-5]|2[0-4]\\d|1\\d\\d|[1-9]?\\d)(\\.(25[0-5]|2[0-4]\\d|1\\d\\d|[1-9]?\\d)){3}$");
    private static final Pattern MACRO_EXPR_PATTERN = Pattern.compile(
            "^([slodipvhcrtSLODIPVHCRT])(\\d*)(r?)([.\\-+,/_=]*)$");

    private SpfRecordParser() {
    }

    /**
     * Parses and validates an SPF TXT record according to RFC 7208.
     */
    public static SpfRecord parse(String txtRecord) {
        if (txtRecord == null || txtRecord.isBlank()) {
            SpfValidationReport report = new SpfValidationReport(
                    false, 0, MAX_DNS_LOOKUPS,
                    List.of("SPF record must not be null or blank"),
                    List.of()
            );
            return new SpfRecord(txtRecord == null ? "" : txtRecord, "", List.of(), Map.of(), report);
        }

        String trimmed = txtRecord.trim();
        String[] tokens = trimmed.split("\\s+");
        List<String> errors = new ArrayList<>();
        List<String> warnings = new ArrayList<>();
        List<SpfMechanism> mechanisms = new ArrayList<>();
        Map<String, SpfModifier> modifiers = new LinkedHashMap<>();

        String version = tokens[0];
        if (!"v=spf1".equalsIgnoreCase(version)) {
            errors.add("SPF record must start with 'v=spf1', found: '" + version + "'");
            SpfValidationReport report = new SpfValidationReport(false, 0, MAX_DNS_LOOKUPS, errors, warnings);
            return new SpfRecord(trimmed, version, List.of(), Map.of(), report);
        }

        int dnsLookups = 0;
        boolean seenAll = false;

        for (int i = 1; i < tokens.length; i++) {
            String token = tokens[i];
            if (token.isEmpty()) {
                continue;
            }

            // Modifier check: contains '=' before any ':' or '/'
            if (isModifierToken(token)) {
                Matcher modMatcher = MODIFIER_PATTERN.matcher(token);
                if (!modMatcher.matches()) {
                    errors.add("Malformed SPF modifier: '" + token + "'");
                    continue;
                }
                String modName = modMatcher.group(1).toLowerCase(Locale.ROOT);
                String modValue = modMatcher.group(2);
                if (modValue.isEmpty()) {
                    errors.add("SPF modifier '" + modName + "' must have a non-empty value");
                    continue;
                }
                if (("redirect".equals(modName) || "exp".equals(modName)) && modifiers.containsKey(modName)) {
                    errors.add("Duplicate SPF modifier '" + modName + "' is forbidden by RFC 7208 §6");
                    continue;
                }
                modifiers.put(modName, new SpfModifier(modName, modValue, token));
                if ("redirect".equals(modName)) {
                    dnsLookups++;
                }
                continue;
            }

            // Mechanism parsing
            if (seenAll) {
                warnings.add("Unreachable mechanism after 'all': '" + token + "'");
            }
            SpfMechanism mech = parseMechanism(token, errors, warnings);
            if (mech != null) {
                mechanisms.add(mech);
                if (mech.type().countsTowardDnsLookup()) {
                    dnsLookups++;
                }
                if (mech.type().isDeprecated()) {
                    warnings.add("Deprecated 'ptr' mechanism used (RFC 7208 §5.5): '" + token + "'");
                }
                if (mech.type() == SpfMechanismType.ALL) {
                    if (seenAll) {
                        warnings.add("Multiple 'all' mechanisms present");
                    }
                    seenAll = true;
                }
            }
        }

        if (seenAll && modifiers.containsKey("redirect")) {
            warnings.add("'redirect' modifier is ignored when an 'all' mechanism is present (RFC 7208 §6.1)");
        }

        if (dnsLookups > MAX_DNS_LOOKUPS) {
            errors.add("DNS lookup count (" + dnsLookups + ") exceeds RFC 7208 limit of " + MAX_DNS_LOOKUPS);
        }

        SpfValidationReport report = new SpfValidationReport(
                errors.isEmpty(), dnsLookups, MAX_DNS_LOOKUPS, errors, warnings);
        return new SpfRecord(trimmed, "v=spf1", mechanisms, modifiers, report);
    }

    /**
     * Expands RFC 7208 §7 SPF macros such as {@code %{s}}, {@code %{l}}, {@code %{o}},
     * {@code %{d}}, {@code %{d2}}, {@code %{ir}}, {@code %{v}}, {@code %{h}}, {@code %%}, {@code %_}, {@code %-}.
     */
    public static String expandMacro(String macroString, SpfMacroContext context) {
        Objects.requireNonNull(macroString, "macroString must not be null");
        Objects.requireNonNull(context, "context must not be null");

        StringBuilder out = new StringBuilder(macroString.length() + 16);
        int i = 0;
        while (i < macroString.length()) {
            char c = macroString.charAt(i);
            if (c != '%') {
                out.append(c);
                i++;
                continue;
            }
            if (i + 1 >= macroString.length()) {
                throw new IllegalArgumentException("Dangling '%' at end of SPF macro string: " + macroString);
            }
            char next = macroString.charAt(i + 1);
            switch (next) {
                case '%' -> {
                    out.append('%');
                    i += 2;
                }
                case '_' -> {
                    out.append(' ');
                    i += 2;
                }
                case '-' -> {
                    out.append("%20");
                    i += 2;
                }
                case '{' -> {
                    int close = macroString.indexOf('}', i + 2);
                    if (close < 0) {
                        throw new IllegalArgumentException("Unclosed macro expression in: " + macroString);
                    }
                    String expr = macroString.substring(i + 2, close);
                    out.append(evaluateMacroExpression(expr, context));
                    i = close + 1;
                }
                default -> throw new IllegalArgumentException(
                        "Invalid SPF macro escape '%" + next + "' in: " + macroString);
            }
        }
        return out.toString();
    }

    private static String evaluateMacroExpression(String expr, SpfMacroContext ctx) {
        Matcher m = MACRO_EXPR_PATTERN.matcher(expr);
        if (!m.matches()) {
            throw new IllegalArgumentException("Invalid SPF macro expression: %{" + expr + "}");
        }
        char rawLetter = m.group(1).charAt(0);
        boolean urlEncode = Character.isUpperCase(rawLetter);
        char letter = Character.toLowerCase(rawLetter);
        String digitsStr = m.group(2);
        boolean reverse = !m.group(3).isEmpty();
        String delimiters = m.group(4).isEmpty() ? "." : m.group(4);

        String value = switch (letter) {
            case 's' -> ctx.sender();
            case 'l' -> ctx.localPart();
            case 'o', 'd' -> ctx.domain();
            case 'i' -> formatIpForMacroI(ctx.ip());
            case 'c' -> ctx.ip();
            case 'v' -> ctx.ip().contains(":") ? "ip6" : "in-addr";
            case 'h' -> ctx.heloDomain();
            case 'r' -> ctx.receivingDomain();
            case 't' -> Long.toString(ctx.timestampEpochSeconds());
            case 'p' -> "unknown";
            default -> throw new IllegalArgumentException("Unsupported macro letter: " + letter);
        };

        if (reverse || !digitsStr.isEmpty()) {
            String splitRegex = "[" + Pattern.quote(delimiters) + "]";
            String[] rawParts = value.split(splitRegex, -1);
            List<String> parts = new ArrayList<>();
            Collections.addAll(parts, rawParts);
            if (reverse) {
                Collections.reverse(parts);
            }
            if (!digitsStr.isEmpty()) {
                int keep = Integer.parseInt(digitsStr);
                if (keep == 0) {
                    throw new IllegalArgumentException("Macro transformer digit cannot be 0: %{" + expr + "}");
                }
                if (keep < parts.size()) {
                    parts = parts.subList(parts.size() - keep, parts.size());
                }
            }
            value = String.join(".", parts);
        }

        if (urlEncode) {
            value = URLEncoder.encode(value, StandardCharsets.UTF_8).replace("+", "%20");
        }
        return value;
    }

    private static String formatIpForMacroI(String ip) {
        if (!ip.contains(":")) {
            return ip;
        }
        // RFC 7208 §7.3: IPv6 expanded to 32 dot-separated hex nibbles
        try {
            byte[] addr = java.net.InetAddress.getByName(ip).getAddress();
            if (addr.length == 16) {
                StringBuilder sb = new StringBuilder(63);
                for (int i = 0; i < addr.length; i++) {
                    int b = addr[i] & 0xFF;
                    if (i > 0) sb.append('.');
                    sb.append(Integer.toHexString((b >>> 4) & 0xF));
                    sb.append('.');
                    sb.append(Integer.toHexString(b & 0xF));
                }
                return sb.toString();
            }
        } catch (Exception ignored) {
            // Fall through to raw IP
        }
        return ip;
    }

    private static boolean isModifierToken(String token) {
        if (SpfQualifier.fromPrefix(token.charAt(0)) != null) {
            return false;
        }
        int eq = token.indexOf('=');
        if (eq <= 0) {
            return false;
        }
        int colon = token.indexOf(':');
        int slash = token.indexOf('/');
        return (colon < 0 || eq < colon) && (slash < 0 || eq < slash);
    }

    private static SpfMechanism parseMechanism(String token, List<String> errors, List<String> warnings) {
        SpfQualifier qualifier = SpfQualifier.fromPrefix(token.charAt(0));
        String body;
        if (qualifier != null) {
            body = token.substring(1);
        } else {
            qualifier = SpfQualifier.PASS;
            body = token;
        }

        if (body.isEmpty()) {
            errors.add("Empty mechanism after qualifier: '" + token + "'");
            return null;
        }

        int colonIdx = body.indexOf(':');
        int slashIdx = body.indexOf('/');
        int splitIdx;
        if (colonIdx >= 0 && (slashIdx < 0 || colonIdx < slashIdx)) {
            splitIdx = colonIdx;
        } else if (slashIdx >= 0) {
            splitIdx = slashIdx;
        } else {
            splitIdx = body.length();
        }

        String keyword = body.substring(0, splitIdx);
        SpfMechanismType type = SpfMechanismType.fromKeyword(keyword);
        if (type == null) {
            errors.add("Unknown SPF mechanism: '" + token + "'");
            return null;
        }

        String rest = body.substring(splitIdx);
        String value = null;
        Integer v4Cidr = null;
        Integer v6Cidr = null;

        switch (type) {
            case ALL -> {
                if (!rest.isEmpty()) {
                    errors.add("'all' mechanism does not accept arguments: '" + token + "'");
                    return null;
                }
            }
            case INCLUDE, EXISTS -> {
                if (!rest.startsWith(":") || rest.length() <= 1) {
                    errors.add("'" + type.keyword() + "' mechanism requires a domain specification: '" + token + "'");
                    return null;
                }
                value = rest.substring(1);
            }
            case IP4 -> {
                if (!rest.startsWith(":") || rest.length() <= 1) {
                    errors.add("'ip4' mechanism requires an IPv4 address: '" + token + "'");
                    return null;
                }
                String ipPart = rest.substring(1);
                int slash = ipPart.indexOf('/');
                String addr = slash >= 0 ? ipPart.substring(0, slash) : ipPart;
                if (!IPV4_PATTERN.matcher(addr).matches()) {
                    errors.add("Invalid IPv4 address in 'ip4' mechanism: '" + token + "'");
                    return null;
                }
                value = addr;
                if (slash >= 0) {
                    v4Cidr = parseCidr(ipPart.substring(slash + 1), 32, token, errors);
                    if (v4Cidr == null) return null;
                }
            }
            case IP6 -> {
                if (!rest.startsWith(":") || rest.length() <= 1) {
                    errors.add("'ip6' mechanism requires an IPv6 address: '" + token + "'");
                    return null;
                }
                String ipPart = rest.substring(1);
                int slash = ipPart.indexOf('/');
                String addr = slash >= 0 ? ipPart.substring(0, slash) : ipPart;
                if (!addr.contains(":")) {
                    errors.add("Invalid IPv6 address in 'ip6' mechanism: '" + token + "'");
                    return null;
                }
                value = addr;
                if (slash >= 0) {
                    v6Cidr = parseCidr(ipPart.substring(slash + 1), 128, token, errors);
                    if (v6Cidr == null) return null;
                }
            }
            case A, MX -> {
                String remaining = rest;
                if (remaining.startsWith(":")) {
                    int s = remaining.indexOf('/');
                    if (s >= 0) {
                        value = remaining.substring(1, s);
                        remaining = remaining.substring(s);
                    } else {
                        value = remaining.substring(1);
                        remaining = "";
                    }
                    if (value.isEmpty()) {
                        errors.add("Empty domain after ':' in '" + token + "'");
                        return null;
                    }
                }
                if (!remaining.isEmpty()) {
                    if (remaining.startsWith("//")) {
                        v6Cidr = parseCidr(remaining.substring(2), 128, token, errors);
                        if (v6Cidr == null) return null;
                    } else if (remaining.startsWith("/")) {
                        int doubleSlash = remaining.indexOf("//", 1);
                        if (doubleSlash >= 0) {
                            v4Cidr = parseCidr(remaining.substring(1, doubleSlash), 32, token, errors);
                            v6Cidr = parseCidr(remaining.substring(doubleSlash + 2), 128, token, errors);
                            if (v4Cidr == null || v6Cidr == null) return null;
                        } else {
                            v4Cidr = parseCidr(remaining.substring(1), 32, token, errors);
                            if (v4Cidr == null) return null;
                        }
                    } else {
                        errors.add("Malformed dual-cidr syntax in '" + token + "'");
                        return null;
                    }
                }
            }
            case PTR -> {
                if (!rest.isEmpty()) {
                    if (!rest.startsWith(":") || rest.length() <= 1) {
                        errors.add("Malformed 'ptr' mechanism: '" + token + "'");
                        return null;
                    }
                    value = rest.substring(1);
                }
            }
        }

        return new SpfMechanism(qualifier, type, value, v4Cidr, v6Cidr, token);
    }

    private static Integer parseCidr(String raw, int max, String token, List<String> errors) {
        if (raw.isEmpty() || !raw.chars().allMatch(Character::isDigit)) {
            errors.add("Invalid CIDR prefix length in '" + token + "'");
            return null;
        }
        try {
            int prefix = Integer.parseInt(raw);
            if (prefix < 0 || prefix > max) {
                errors.add("CIDR prefix out of range (0.." + max + ") in '" + token + "'");
                return null;
            }
            return prefix;
        } catch (NumberFormatException e) {
            errors.add("Invalid CIDR prefix length in '" + token + "'");
            return null;
        }
    }
}
