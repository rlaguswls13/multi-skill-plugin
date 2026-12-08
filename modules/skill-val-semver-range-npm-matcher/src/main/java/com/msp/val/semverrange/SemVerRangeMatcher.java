package com.msp.val.semverrange;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Pure Java 21 NPM/Maven-style SemVer range matcher supporting:
 * <ul>
 *   <li>Caret ranges: {@code ^1.2.3}, {@code ^0.2.3}, {@code ^0.0.3}</li>
 *   <li>Tilde ranges: {@code ~1.2.3}, {@code ~1.2}, {@code ~1}</li>
 *   <li>Comparator intersections (AND): {@code >=1.0.0 <2.0.0}, {@code >1.0.0 <=1.5.0}</li>
 *   <li>X-ranges & wildcards: {@code 1.2.x}, {@code 1.x}, {@code 1.*}, {@code *}</li>
 *   <li>Hyphen ranges: {@code 1.2.3 - 2.3.4}</li>
 *   <li>OR unions: {@code ^1.2.0 || >=3.0.0 <4.0.0}</li>
 *   <li>Best version selection via {@link #maxSatisfying(Collection, String)}</li>
 * </ul>
 */
public final class SemVerRangeMatcher {

    private static final Pattern PARTIAL_PATTERN = Pattern.compile(
            "^v?(0|[1-9]\\d*|\\*|x|X)"
                    + "(?:\\.(0|[1-9]\\d*|\\*|x|X))?"
                    + "(?:\\.(0|[1-9]\\d*|\\*|x|X))?"
                    + "(?:-([0-9a-zA-Z.-]+))?"
                    + "(?:\\+([0-9a-zA-Z.-]+))?$");

    private SemVerRangeMatcher() {
    }

    public static boolean satisfies(String version, String range) {
        return satisfies(SemVer.parse(version), range);
    }

    public static boolean satisfies(SemVer version, String range) {
        if (version == null) {
            throw new IllegalArgumentException("Version must not be null");
        }
        List<List<Comparator>> clauses = parseRange(range);
        for (List<Comparator> clause : clauses) {
            if (matchesClause(version, clause)) {
                return true;
            }
        }
        return false;
    }

    /**
     * Returns the highest SemVer string in {@code versions} that satisfies {@code range},
     * or {@link Optional#empty()} if none match.
     */
    public static Optional<String> maxSatisfying(Collection<String> versions, String range) {
        if (versions == null) {
            throw new IllegalArgumentException("Versions collection must not be null");
        }
        List<List<Comparator>> clauses = parseRange(range);
        String bestRaw = null;
        SemVer bestParsed = null;

        for (String raw : versions) {
            SemVer parsed = SemVer.parse(raw);
            boolean matched = false;
            for (List<Comparator> clause : clauses) {
                if (matchesClause(parsed, clause)) {
                    matched = true;
                    break;
                }
            }
            if (matched && (bestParsed == null || parsed.compareTo(bestParsed) > 0)) {
                bestParsed = parsed;
                bestRaw = raw;
            }
        }
        return Optional.ofNullable(bestRaw);
    }

    private static boolean matchesClause(SemVer version, List<Comparator> comparators) {
        for (Comparator comp : comparators) {
            if (!comp.matches(version)) {
                return false;
            }
        }
        if (version.hasPrerelease()) {
            // NPM SemVer rule: a prerelease version only satisfies a comparator set if at least one
            // comparator explicitly specifies a prerelease on the same [major, minor, patch] tuple.
            boolean allowedPrerelease = false;
            for (Comparator comp : comparators) {
                if (comp.target.hasPrerelease()
                        && !comp.syntheticUpperBound
                        && comp.target.sameCoreTuple(version)) {
                    allowedPrerelease = true;
                    break;
                }
            }
            return allowedPrerelease;
        }
        return true;
    }

    private static List<List<Comparator>> parseRange(String range) {
        if (range == null || range.isBlank()) {
            throw new IllegalArgumentException("SemVer range must not be null or blank");
        }
        String[] rawClauses = range.split("\\|\\|", -1);
        List<List<Comparator>> clauses = new ArrayList<>();
        for (String rawClause : rawClauses) {
            String trimmed = rawClause.trim();
            if (trimmed.isEmpty()) {
                throw new IllegalArgumentException("Empty clause in SemVer range: '" + range + "'");
            }
            clauses.add(parseClause(trimmed));
        }
        return clauses;
    }

    private static List<Comparator> parseClause(String clause) {
        // Normalize operator spacing such as ">= 1.0.0" -> ">=1.0.0"
        String normalized = clause.replaceAll("([<>]=?|=|\\^|~)\\s+", "$1");

        // Handle hyphen range: "1.2.3 - 2.3.4"
        String[] hyphenParts = normalized.split("\\s+-\\s+");
        if (hyphenParts.length == 2) {
            List<Comparator> result = new ArrayList<>();
            Partial low = parsePartial(hyphenParts[0].trim());
            Partial high = parsePartial(hyphenParts[1].trim());
            result.add(new Comparator(Op.GTE, low.lowerBound(), false));
            if (high.isFull()) {
                result.add(new Comparator(Op.LTE, high.lowerBound(), false));
            } else {
                result.add(new Comparator(Op.LT, high.upperBoundExclusive(), true));
            }
            return result;
        } else if (hyphenParts.length > 2) {
            throw new IllegalArgumentException("Invalid hyphen range: '" + clause + "'");
        }

        String[] tokens = normalized.split("\\s+");
        List<Comparator> comparators = new ArrayList<>();
        for (String token : tokens) {
            if (token.isEmpty()) {
                continue;
            }
            comparators.addAll(parseToken(token));
        }
        if (comparators.isEmpty()) {
            throw new IllegalArgumentException("No comparators parsed from clause: '" + clause + "'");
        }
        return comparators;
    }

    private static List<Comparator> parseToken(String token) {
        if (token.startsWith("^")) {
            return expandCaret(parsePartial(token.substring(1)));
        }
        if (token.startsWith("~")) {
            return expandTilde(parsePartial(token.substring(1)));
        }
        if (token.startsWith(">=")) {
            Partial p = parsePartial(token.substring(2));
            return List.of(new Comparator(Op.GTE, p.lowerBound(), false));
        }
        if (token.startsWith("<=")) {
            Partial p = parsePartial(token.substring(2));
            if (p.isFull()) {
                return List.of(new Comparator(Op.LTE, p.lowerBound(), false));
            }
            return List.of(new Comparator(Op.LT, p.upperBoundExclusive(), true));
        }
        if (token.startsWith(">")) {
            Partial p = parsePartial(token.substring(1));
            if (p.isFull()) {
                return List.of(new Comparator(Op.GT, p.lowerBound(), false));
            }
            return List.of(new Comparator(Op.GTE, p.upperBoundExclusiveNoPre(), false));
        }
        if (token.startsWith("<")) {
            Partial p = parsePartial(token.substring(1));
            return List.of(new Comparator(Op.LT, p.lowerBound(), false));
        }
        if (token.startsWith("=")) {
            return expandExactOrXRange(parsePartial(token.substring(1)));
        }
        return expandExactOrXRange(parsePartial(token));
    }

    private static List<Comparator> expandCaret(Partial p) {
        if (p.major == null) {
            return List.of(new Comparator(Op.GTE, SemVer.of(0, 0, 0), false));
        }
        SemVer lower = p.lowerBound();
        SemVer upper;
        if (p.major > 0) {
            upper = new SemVer(p.major + 1, 0, 0, "0", null);
        } else if (p.minor != null && p.minor > 0) {
            upper = new SemVer(0, p.minor + 1, 0, "0", null);
        } else if (p.minor == null) {
            upper = new SemVer(1, 0, 0, "0", null);
        } else if (p.patch != null) {
            upper = new SemVer(0, 0, p.patch + 1, "0", null);
        } else {
            upper = new SemVer(0, 1, 0, "0", null);
        }
        return List.of(
                new Comparator(Op.GTE, lower, false),
                new Comparator(Op.LT, upper, true));
    }

    private static List<Comparator> expandTilde(Partial p) {
        if (p.major == null) {
            return List.of(new Comparator(Op.GTE, SemVer.of(0, 0, 0), false));
        }
        SemVer lower = p.lowerBound();
        SemVer upper = (p.minor == null)
                ? new SemVer(p.major + 1, 0, 0, "0", null)
                : new SemVer(p.major, p.minor + 1, 0, "0", null);
        return List.of(
                new Comparator(Op.GTE, lower, false),
                new Comparator(Op.LT, upper, true));
    }

    private static List<Comparator> expandExactOrXRange(Partial p) {
        if (p.major == null) {
            return List.of(new Comparator(Op.GTE, SemVer.of(0, 0, 0), false));
        }
        if (p.isFull()) {
            return List.of(new Comparator(Op.EQ, p.lowerBound(), false));
        }
        return List.of(
                new Comparator(Op.GTE, p.lowerBound(), false),
                new Comparator(Op.LT, p.upperBoundExclusive(), true));
    }

    private static Partial parsePartial(String raw) {
        if (raw == null || raw.isBlank()) {
            throw new IllegalArgumentException("Invalid empty version comparator");
        }
        Matcher m = PARTIAL_PATTERN.matcher(raw.trim());
        if (!m.matches()) {
            throw new IllegalArgumentException("Invalid SemVer range token: '" + raw + "'");
        }
        Integer major = parsePart(m.group(1));
        Integer minor = parsePart(m.group(2));
        Integer patch = parsePart(m.group(3));
        String pre = m.group(4);
        if ((major == null && (minor != null || patch != null)) || (minor == null && patch != null)) {
            throw new IllegalArgumentException("Invalid wildcard placement in SemVer token: '" + raw + "'");
        }
        return new Partial(major, minor, patch, pre);
    }

    private static Integer parsePart(String part) {
        if (part == null || "*".equals(part) || "x".equalsIgnoreCase(part)) {
            return null;
        }
        return Integer.parseInt(part);
    }

    private enum Op {
        EQ, GT, GTE, LT, LTE
    }

    private record Comparator(Op op, SemVer target, boolean syntheticUpperBound) {
        boolean matches(SemVer candidate) {
            int cmp = candidate.compareTo(target);
            return switch (op) {
                case EQ -> cmp == 0;
                case GT -> cmp > 0;
                case GTE -> cmp >= 0;
                case LT -> cmp < 0;
                case LTE -> cmp <= 0;
            };
        }
    }

    private record Partial(Integer major, Integer minor, Integer patch, String prerelease) {
        boolean isFull() {
            return major != null && minor != null && patch != null;
        }

        SemVer lowerBound() {
            int maj = major == null ? 0 : major;
            int min = minor == null ? 0 : minor;
            int pat = patch == null ? 0 : patch;
            return new SemVer(maj, min, pat, isFull() ? prerelease : null, null);
        }

        SemVer upperBoundExclusive() {
            if (major == null) {
                return new SemVer(Integer.MAX_VALUE, 0, 0, null, null);
            }
            if (minor == null) {
                return new SemVer(major + 1, 0, 0, "0", null);
            }
            return new SemVer(major, minor + 1, 0, "0", null);
        }

        SemVer upperBoundExclusiveNoPre() {
            if (major == null) {
                return SemVer.of(Integer.MAX_VALUE, 0, 0);
            }
            if (minor == null) {
                return SemVer.of(major + 1, 0, 0);
            }
            return SemVer.of(major, minor + 1, 0);
        }
    }
}
