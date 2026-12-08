package com.msp.dsl.convcommit;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Conventional Commits 1.0.0 parser and Semantic Versioning bump calculator.
 *
 * <p>Format:
 * <pre>
 * &lt;type&gt;[optional (scope)][optional !]: &lt;description&gt;
 *
 * [optional body]
 *
 * [optional footer(s)]
 * </pre>
 */
public final class ConventionalCommitParser {

    private static final Pattern HEADER_PATTERN = Pattern.compile(
            "^([a-zA-Z][a-zA-Z0-9_-]*)(?:\\(([^()\\r\\n]+)\\))?(!)?:\\s+(.+)$"
    );

    private static final Pattern FOOTER_PATTERN = Pattern.compile(
            "^(BREAKING CHANGE|BREAKING-CHANGE|[A-Za-z0-9-]+)(?::\\s+|\\s+#)(.+)$"
    );

    private ConventionalCommitParser() {
    }

    /**
     * Parses a raw Git commit message according to Conventional Commits 1.0.0.
     *
     * @throws IllegalArgumentException if the commit header does not conform to the specification
     */
    public static ConventionalCommit parse(String rawMessage) {
        if (rawMessage == null || rawMessage.isBlank()) {
            throw new IllegalArgumentException("Commit message must not be null or blank");
        }

        String normalized = rawMessage.replace("\r\n", "\n").replace('\r', '\n');
        String[] lines = normalized.split("\n", -1);

        String header = lines[0].trim();
        Matcher headerMatcher = HEADER_PATTERN.matcher(header);
        if (!headerMatcher.matches()) {
            throw new IllegalArgumentException("Invalid Conventional Commit header: '" + header + "'");
        }

        String type = headerMatcher.group(1);
        String rawScope = headerMatcher.group(2);
        Optional<String> scope = (rawScope == null || rawScope.isBlank())
                ? Optional.empty()
                : Optional.of(rawScope.trim());
        boolean bangBreaking = headerMatcher.group(3) != null;
        String description = headerMatcher.group(4).trim();

        // Find body & footers starting after line 0
        int startIdx = 1;
        while (startIdx < lines.length && lines[startIdx].isBlank()) {
            startIdx++;
        }

        List<String> bodyLines = new ArrayList<>();
        List<CommitFooter> footers = new ArrayList<>();

        int footerStart = findFooterStartIndex(lines, startIdx);

        if (footerStart == -1) {
            for (int i = startIdx; i < lines.length; i++) {
                bodyLines.add(lines[i]);
            }
        } else {
            for (int i = startIdx; i < footerStart; i++) {
                bodyLines.add(lines[i]);
            }
            parseFooters(lines, footerStart, footers);
        }

        String bodyText = trimTrailingBlankLines(bodyLines);
        Optional<String> body = bodyText.isEmpty() ? Optional.empty() : Optional.of(bodyText);

        Optional<String> breakingNote = footers.stream()
                .filter(CommitFooter::isBreakingChange)
                .map(CommitFooter::value)
                .findFirst();

        boolean breaking = bangBreaking || breakingNote.isPresent();

        return new ConventionalCommit(type, scope, breaking, description, body, footers, breakingNote);
    }

    /**
     * Attempts to parse a commit message, returning {@link Optional#empty()} if it is not conventional.
     */
    public static Optional<ConventionalCommit> tryParse(String rawMessage) {
        try {
            return Optional.of(parse(rawMessage));
        } catch (IllegalArgumentException e) {
            return Optional.empty();
        }
    }

    /**
     * Determines the SemVer bump required by a single Conventional Commit.
     */
    public static SemVerBump determineBump(ConventionalCommit commit) {
        if (commit == null) {
            return SemVerBump.NONE;
        }
        if (commit.breaking()) {
            return SemVerBump.MAJOR;
        }
        return switch (commit.type().toLowerCase()) {
            case "feat" -> SemVerBump.MINOR;
            case "fix" -> SemVerBump.PATCH;
            default -> SemVerBump.NONE;
        };
    }

    /**
     * Determines the highest SemVer bump required across a list of Conventional Commits.
     */
    public static SemVerBump determineBump(List<ConventionalCommit> commits) {
        SemVerBump highest = SemVerBump.NONE;
        if (commits == null) {
            return highest;
        }
        for (ConventionalCommit commit : commits) {
            highest = highest.max(determineBump(commit));
        }
        return highest;
    }

    /**
     * Calculates the next semantic version string given the current version and commits since last release.
     */
    public static String calculateNextVersion(String currentVersion, List<ConventionalCommit> commits) {
        SemVer current = SemVer.parse(currentVersion);
        SemVerBump bump = determineBump(commits);
        return current.bump(bump).toString();
    }

    private static int findFooterStartIndex(String[] lines, int startIdx) {
        if (startIdx >= lines.length) {
            return -1;
        }
        // Scan from the bottom up to locate the trailing block of footers
        int lastNonBlank = lines.length - 1;
        while (lastNonBlank >= startIdx && lines[lastNonBlank].isBlank()) {
            lastNonBlank--;
        }
        if (lastNonBlank < startIdx) {
            return -1;
        }

        int candidate = -1;
        for (int i = startIdx; i <= lastNonBlank; i++) {
            if (FOOTER_PATTERN.matcher(lines[i]).matches()) {
                // Verify all remaining lines either match a footer, are continuation lines, or blank
                if (isValidFooterBlock(lines, i, lastNonBlank)) {
                    candidate = i;
                    break;
                }
            }
        }
        return candidate;
    }

    private static boolean isValidFooterBlock(String[] lines, int from, int to) {
        boolean sawFooter = false;
        for (int i = from; i <= to; i++) {
            String line = lines[i];
            if (FOOTER_PATTERN.matcher(line).matches()) {
                sawFooter = true;
            } else if (line.isBlank()) {
                // Blank lines between footers or multi-line footer paragraphs are allowed
            } else if (sawFooter) {
                // Continuation line for the current footer
            } else {
                return false;
            }
        }
        return sawFooter;
    }

    private static void parseFooters(String[] lines, int footerStart, List<CommitFooter> out) {
        String currentToken = null;
        StringBuilder currentValue = null;

        for (int i = footerStart; i < lines.length; i++) {
            String line = lines[i];
            Matcher matcher = FOOTER_PATTERN.matcher(line);
            if (matcher.matches()) {
                if (currentToken != null) {
                    out.add(new CommitFooter(currentToken, currentValue.toString().trim()));
                }
                currentToken = matcher.group(1);
                currentValue = new StringBuilder(matcher.group(2).trim());
            } else if (currentToken != null) {
                currentValue.append('\n').append(line);
            }
        }
        if (currentToken != null) {
            out.add(new CommitFooter(currentToken, currentValue.toString().trim()));
        }
    }

    private static String trimTrailingBlankLines(List<String> lines) {
        int end = lines.size() - 1;
        while (end >= 0 && lines.get(end).isBlank()) {
            end--;
        }
        if (end < 0) {
            return "";
        }
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i <= end; i++) {
            if (i > 0) {
                sb.append('\n');
            }
            sb.append(lines.get(i));
        }
        return sb.toString();
    }
}
