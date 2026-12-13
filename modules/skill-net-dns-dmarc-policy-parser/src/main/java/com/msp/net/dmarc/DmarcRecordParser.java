package com.msp.net.dmarc;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Pure Java 21 RFC 7489 DMARC (Domain-based Message Authentication, Reporting, and Conformance)
 * TXT record parser and policy validator.
 */
public final class DmarcRecordParser {

    public static final int DEFAULT_PERCENTAGE = 100;
    public static final long DEFAULT_REPORT_INTERVAL_SECONDS = 86_400L;
    public static final String DEFAULT_REPORT_FORMAT = "afrf";

    private static final Set<String> VALID_FO_OPTIONS = Set.of("0", "1", "d", "s");
    private static final Pattern SIZE_PATTERN = Pattern.compile("^(\\d+)([kmgtKMGT])?$");

    private DmarcRecordParser() {
    }

    /**
     * Parses and validates a DMARC TXT record string (typically published at {@code _dmarc.<domain>}).
     */
    public static DmarcRecord parse(String txtRecord) {
        if (txtRecord == null || txtRecord.isBlank()) {
            return invalidEmpty(txtRecord == null ? "" : txtRecord, "DMARC record must not be null or blank");
        }

        String trimmed = txtRecord.trim();
        String[] segments = trimmed.split(";");
        List<String> errors = new ArrayList<>();
        List<String> warnings = new ArrayList<>();
        Map<String, String> rawTags = new LinkedHashMap<>();

        List<String> orderedTagNames = new ArrayList<>();
        for (String rawSeg : segments) {
            String seg = rawSeg.trim();
            if (seg.isEmpty()) {
                continue;
            }
            int eq = seg.indexOf('=');
            if (eq <= 0) {
                errors.add("Malformed DMARC tag (missing '='): '" + seg + "'");
                continue;
            }
            String tag = seg.substring(0, eq).trim().toLowerCase(Locale.ROOT);
            String value = seg.substring(eq + 1).trim();
            if (rawTags.containsKey(tag)) {
                errors.add("Duplicate DMARC tag: '" + tag + "'");
                continue;
            }
            rawTags.put(tag, value);
            orderedTagNames.add(tag);
        }

        if (orderedTagNames.isEmpty()) {
            return invalidEmpty(trimmed, "DMARC record contains no valid tags");
        }

        // RFC 7489 §6.3: v=DMARC1 MUST appear first
        String version = rawTags.getOrDefault("v", "");
        if (!"v".equals(orderedTagNames.get(0))) {
            errors.add("DMARC version tag 'v=DMARC1' must be the first tag");
        }
        if (!"DMARC1".equals(version)) {
            errors.add("Invalid or missing DMARC version (expected 'DMARC1'): '" + version + "'");
        }

        // Required policy tag 'p'
        DmarcPolicy policy = null;
        if (!rawTags.containsKey("p")) {
            errors.add("Required DMARC policy tag 'p' is missing");
        } else {
            policy = DmarcPolicy.fromValue(rawTags.get("p"));
            if (policy == null) {
                errors.add("Invalid DMARC policy 'p': '" + rawTags.get("p") + "' (expected none, quarantine, or reject)");
            }
            if (orderedTagNames.size() >= 2 && !"p".equals(orderedTagNames.get(1))) {
                warnings.add("RFC 7489 §6.3 recommends 'p' immediately follow 'v=DMARC1'");
            }
        }

        // Optional subdomain policy 'sp'
        boolean spExplicit = rawTags.containsKey("sp");
        DmarcPolicy subdomainPolicy = policy;
        if (spExplicit) {
            DmarcPolicy parsedSp = DmarcPolicy.fromValue(rawTags.get("sp"));
            if (parsedSp == null) {
                errors.add("Invalid DMARC subdomain policy 'sp': '" + rawTags.get("sp") + "'");
            } else {
                subdomainPolicy = parsedSp;
            }
        }

        // Optional percentage 'pct' (0..100, default 100)
        int pct = DEFAULT_PERCENTAGE;
        if (rawTags.containsKey("pct")) {
            try {
                pct = Integer.parseInt(rawTags.get("pct"));
                if (pct < 0 || pct > 100) {
                    errors.add("DMARC 'pct' must be between 0 and 100, found: " + pct);
                }
            } catch (NumberFormatException e) {
                errors.add("Invalid integer for DMARC 'pct': '" + rawTags.get("pct") + "'");
            }
        }

        // Optional alignment modes 'adkim', 'aspf' (default RELAXED)
        DmarcAlignmentMode adkim = DmarcAlignmentMode.RELAXED;
        if (rawTags.containsKey("adkim")) {
            DmarcAlignmentMode parsed = DmarcAlignmentMode.fromCode(rawTags.get("adkim"));
            if (parsed == null) {
                errors.add("Invalid DMARC 'adkim' alignment mode: '" + rawTags.get("adkim") + "' (expected 'r' or 's')");
            } else {
                adkim = parsed;
            }
        }

        DmarcAlignmentMode aspf = DmarcAlignmentMode.RELAXED;
        if (rawTags.containsKey("aspf")) {
            DmarcAlignmentMode parsed = DmarcAlignmentMode.fromCode(rawTags.get("aspf"));
            if (parsed == null) {
                errors.add("Invalid DMARC 'aspf' alignment mode: '" + rawTags.get("aspf") + "' (expected 'r' or 's')");
            } else {
                aspf = parsed;
            }
        }

        // Optional report URIs 'rua', 'ruf'
        List<DmarcReportUri> ruaUris = rawTags.containsKey("rua")
                ? parseReportUris("rua", rawTags.get("rua"), errors)
                : List.of();
        List<DmarcReportUri> rufUris = rawTags.containsKey("ruf")
                ? parseReportUris("ruf", rawTags.get("ruf"), errors)
                : List.of();

        // Optional failure reporting options 'fo' (default ["0"])
        List<String> foOptions = List.of("0");
        if (rawTags.containsKey("fo")) {
            String rawFo = rawTags.get("fo");
            String[] parts = rawFo.split(":");
            List<String> parsedFo = new ArrayList<>();
            for (String part : parts) {
                String opt = part.trim().toLowerCase(Locale.ROOT);
                if (!VALID_FO_OPTIONS.contains(opt)) {
                    errors.add("Invalid DMARC 'fo' option: '" + part + "' (expected 0, 1, d, or s)");
                } else if (!parsedFo.contains(opt)) {
                    parsedFo.add(opt);
                }
            }
            if (!parsedFo.isEmpty()) {
                foOptions = List.copyOf(parsedFo);
            }
        }

        // Optional report format 'rf' (default "afrf")
        String rf = rawTags.getOrDefault("rf", DEFAULT_REPORT_FORMAT);
        if (rf.isBlank()) {
            errors.add("DMARC 'rf' report format must not be blank");
        }

        // Optional report interval 'ri' (default 86400)
        long ri = DEFAULT_REPORT_INTERVAL_SECONDS;
        if (rawTags.containsKey("ri")) {
            try {
                ri = Long.parseLong(rawTags.get("ri"));
                if (ri <= 0) {
                    errors.add("DMARC 'ri' report interval must be positive, found: " + ri);
                }
            } catch (NumberFormatException e) {
                errors.add("Invalid integer for DMARC 'ri': '" + rawTags.get("ri") + "'");
            }
        }

        // Operational / security warnings
        if (policy == DmarcPolicy.NONE && ruaUris.isEmpty()) {
            warnings.add("Policy is 'p=none' without 'rua' aggregate reporting; DMARC has no monitoring or enforcement effect");
        }
        if (policy != null && policy.isEnforcing() && pct < 100 && pct >= 0) {
            warnings.add("Partial DMARC enforcement active (pct=" + pct + "%); consider ramping to pct=100");
        }

        DmarcValidationReport report = new DmarcValidationReport(errors.isEmpty(), errors, warnings);
        return new DmarcRecord(
                trimmed, version, policy, subdomainPolicy, spExplicit,
                pct, adkim, aspf, ruaUris, rufUris, foOptions, rf, ri, rawTags, report
        );
    }

    private static List<DmarcReportUri> parseReportUris(String tagName, String rawList, List<String> errors) {
        if (rawList == null || rawList.isBlank()) {
            errors.add("DMARC '" + tagName + "' tag must not be empty");
            return List.of();
        }
        String[] entries = rawList.split(",");
        List<DmarcReportUri> result = new ArrayList<>(entries.length);
        for (String entry : entries) {
            String token = entry.trim();
            if (token.isEmpty()) {
                errors.add("Empty URI entry in DMARC '" + tagName + "'");
                continue;
            }
            String uriPart = token;
            Long maxSize = null;
            int bang = token.lastIndexOf('!');
            if (bang >= 0) {
                uriPart = token.substring(0, bang).trim();
                String sizeSpec = token.substring(bang + 1).trim();
                maxSize = parseSizeLimit(sizeSpec, token, errors);
            }
            int colon = uriPart.indexOf(':');
            if (colon <= 0 || colon == uriPart.length() - 1) {
                errors.add("Invalid URI in DMARC '" + tagName + "': '" + token + "'");
                continue;
            }
            String scheme = uriPart.substring(0, colon).toLowerCase(Locale.ROOT);
            String address = uriPart.substring(colon + 1);
            if ("mailto".equals(scheme) && (!address.contains("@") || address.startsWith("@") || address.endsWith("@"))) {
                errors.add("Invalid mailto address in DMARC '" + tagName + "': '" + token + "'");
                continue;
            }
            result.add(new DmarcReportUri(uriPart, scheme, address, maxSize, token));
        }
        return List.copyOf(result);
    }

    private static Long parseSizeLimit(String sizeSpec, String token, List<String> errors) {
        Matcher m = SIZE_PATTERN.matcher(sizeSpec);
        if (!m.matches()) {
            errors.add("Invalid DMARC URI size limit in '" + token + "'");
            return null;
        }
        long base = Long.parseLong(m.group(1));
        String unit = m.group(2);
        if (unit == null) {
            return base;
        }
        return switch (unit.toLowerCase(Locale.ROOT)) {
            case "k" -> base * 1024L;
            case "m" -> base * 1024L * 1024L;
            case "g" -> base * 1024L * 1024L * 1024L;
            case "t" -> base * 1024L * 1024L * 1024L * 1024L;
            default -> base;
        };
    }

    private static DmarcRecord invalidEmpty(String raw, String error) {
        DmarcValidationReport report = new DmarcValidationReport(false, List.of(error), List.of());
        return new DmarcRecord(
                raw, "", null, null, false,
                DEFAULT_PERCENTAGE, DmarcAlignmentMode.RELAXED, DmarcAlignmentMode.RELAXED,
                List.of(), List.of(), List.of("0"), DEFAULT_REPORT_FORMAT, DEFAULT_REPORT_INTERVAL_SECONDS,
                Map.of(), report
        );
    }
}
