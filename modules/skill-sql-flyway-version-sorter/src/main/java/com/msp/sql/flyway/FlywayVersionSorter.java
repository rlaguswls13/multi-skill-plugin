package com.msp.sql.flyway;

import java.math.BigInteger;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Pure Java 21 parser, semantic/numeric version sorter, and validator for Flyway-style
 * SQL migration filenames ({@code V<ver>__<desc>.sql}, {@code R__<desc>.sql}, {@code U<ver>__<desc>.sql}).
 */
public final class FlywayVersionSorter {

    private static final Pattern VERSIONED_OR_UNDO =
            Pattern.compile("^([VU])([0-9]+(?:[._][0-9]+)*)__([A-Za-z0-9_\\- ]+)\\.sql$");
    private static final Pattern REPEATABLE =
            Pattern.compile("^R__([A-Za-z0-9_\\- ]+)\\.sql$");

    private FlywayVersionSorter() {
    }

    /**
     * Parses a single Flyway migration filename (or path ending with a filename).
     */
    public static MigrationFile parse(String rawPathOrFileName) {
        if (rawPathOrFileName == null || rawPathOrFileName.isBlank()) {
            throw new IllegalArgumentException("Migration filename must not be blank");
        }
        String fileName = extractFileName(rawPathOrFileName.trim());

        Matcher rMatcher = REPEATABLE.matcher(fileName);
        if (rMatcher.matches()) {
            String desc = normalizeDescription(rMatcher.group(1));
            if (desc.isBlank()) {
                throw new IllegalArgumentException("Repeatable migration description is blank: " + fileName);
            }
            return new MigrationFile(fileName, MigrationType.REPEATABLE, null, desc);
        }

        Matcher vuMatcher = VERSIONED_OR_UNDO.matcher(fileName);
        if (vuMatcher.matches()) {
            MigrationType type = "V".equals(vuMatcher.group(1)) ? MigrationType.VERSIONED : MigrationType.UNDO;
            MigrationVersion version = MigrationVersion.parse(vuMatcher.group(2));
            String desc = normalizeDescription(vuMatcher.group(3));
            if (desc.isBlank()) {
                throw new IllegalArgumentException("Migration description is blank: " + fileName);
            }
            return new MigrationFile(fileName, type, version, desc);
        }

        throw new IllegalArgumentException("Invalid Flyway migration filename: " + fileName);
    }

    /**
     * Parses and sorts migration filenames in Flyway execution order:
     * <ol>
     *     <li>{@code VERSIONED} ({@code V*}) ascending by {@link MigrationVersion}</li>
     *     <li>{@code REPEATABLE} ({@code R__*}) ascending lexicographically by description</li>
     *     <li>{@code UNDO} ({@code U*}) descending by {@link MigrationVersion}</li>
     * </ol>
     */
    public static List<MigrationFile> sort(List<String> fileNames) {
        Objects.requireNonNull(fileNames, "fileNames must not be null");
        List<MigrationFile> parsed = new ArrayList<>(fileNames.size());
        for (String name : fileNames) {
            parsed.add(parse(name));
        }
        return sortParsed(parsed);
    }

    /**
     * Parses, sorts, and validates migration filenames with sequential integer version gap detection enabled.
     */
    public static MigrationValidationReport validate(List<String> fileNames) {
        return validate(fileNames, true);
    }

    /**
     * Parses, sorts, and validates migration filenames, reporting invalid names, duplicate versions,
     * duplicate repeatable descriptions, orphan undo scripts, and optional sequential version gaps.
     */
    public static MigrationValidationReport validate(List<String> fileNames, boolean checkSequentialGaps) {
        Objects.requireNonNull(fileNames, "fileNames must not be null");

        List<MigrationFile> parsed = new ArrayList<>();
        List<ValidationIssue> issues = new ArrayList<>();

        for (String raw : fileNames) {
            if (raw == null || raw.isBlank()) {
                issues.add(new ValidationIssue(
                        ValidationIssueType.INVALID_FILENAME,
                        "<blank>",
                        "Migration filename must not be null or blank"
                ));
                continue;
            }
            try {
                parsed.add(parse(raw));
            } catch (IllegalArgumentException ex) {
                issues.add(new ValidationIssue(
                        ValidationIssueType.INVALID_FILENAME,
                        extractFileName(raw.trim()),
                        ex.getMessage()
                ));
            }
        }

        List<MigrationFile> sorted = sortParsed(parsed);

        Map<MigrationVersion, MigrationFile> seenVersioned = new LinkedHashMap<>();
        Map<MigrationVersion, MigrationFile> seenUndo = new LinkedHashMap<>();
        Set<String> seenRepeatableDesc = new LinkedHashSet<>();

        for (MigrationFile file : sorted) {
            switch (file.type()) {
                case VERSIONED -> {
                    MigrationFile existing = seenVersioned.putIfAbsent(file.version(), file);
                    if (existing != null) {
                        issues.add(new ValidationIssue(
                                ValidationIssueType.DUPLICATE_VERSION,
                                file.fileName(),
                                "Duplicate versioned migration " + file.version().normalized()
                                        + " (conflicts with " + existing.fileName() + ")"
                        ));
                    }
                }
                case UNDO -> {
                    MigrationFile existing = seenUndo.putIfAbsent(file.version(), file);
                    if (existing != null) {
                        issues.add(new ValidationIssue(
                                ValidationIssueType.DUPLICATE_VERSION,
                                file.fileName(),
                                "Duplicate undo migration " + file.version().normalized()
                                        + " (conflicts with " + existing.fileName() + ")"
                        ));
                    }
                }
                case REPEATABLE -> {
                    String key = file.description().toLowerCase();
                    if (!seenRepeatableDesc.add(key)) {
                        issues.add(new ValidationIssue(
                                ValidationIssueType.DUPLICATE_REPEATABLE_DESCRIPTION,
                                file.fileName(),
                                "Duplicate repeatable migration description: " + file.description()
                        ));
                    }
                }
            }
        }

        // Check orphan undo scripts (U<v> without matching V<v>)
        for (MigrationFile file : sorted) {
            if (file.type() == MigrationType.UNDO && !seenVersioned.containsKey(file.version())) {
                issues.add(new ValidationIssue(
                        ValidationIssueType.ORPHAN_UNDO,
                        file.fileName(),
                        "Undo migration " + file.fileName() + " has no matching versioned migration V"
                                + file.version().normalized()
                ));
            }
        }

        // Optional sequential gap check for simple integer versions (e.g. V1, V2, V4 -> gap at 3)
        if (checkSequentialGaps) {
            List<MigrationFile> uniqueVersioned = new ArrayList<>(seenVersioned.values());
            if (uniqueVersioned.size() >= 2 && allSingleSegmentSmallIntegers(uniqueVersioned)) {
                for (int i = 1; i < uniqueVersioned.size(); i++) {
                    BigInteger prev = uniqueVersioned.get(i - 1).version().segments().get(0);
                    BigInteger curr = uniqueVersioned.get(i).version().segments().get(0);
                    if (curr.subtract(prev).compareTo(BigInteger.ONE) > 0) {
                        issues.add(new ValidationIssue(
                                ValidationIssueType.VERSION_GAP,
                                uniqueVersioned.get(i).fileName(),
                                "Sequential version gap detected between V" + prev + " and V" + curr
                        ));
                    }
                }
            }
        }

        return new MigrationValidationReport(sorted, issues);
    }

    private static boolean allSingleSegmentSmallIntegers(List<MigrationFile> files) {
        BigInteger maxSequential = BigInteger.valueOf(100_000L);
        for (MigrationFile file : files) {
            List<BigInteger> segs = file.version().segments();
            if (segs.size() != 1 || segs.get(0).compareTo(maxSequential) > 0) {
                return false;
            }
        }
        return true;
    }

    private static List<MigrationFile> sortParsed(List<MigrationFile> files) {
        List<MigrationFile> versioned = new ArrayList<>();
        List<MigrationFile> repeatable = new ArrayList<>();
        List<MigrationFile> undo = new ArrayList<>();

        for (MigrationFile file : files) {
            switch (file.type()) {
                case VERSIONED -> versioned.add(file);
                case REPEATABLE -> repeatable.add(file);
                case UNDO -> undo.add(file);
            }
        }

        versioned.sort(Comparator.comparing(MigrationFile::version)
                .thenComparing(MigrationFile::fileName));
        repeatable.sort(Comparator.comparing(MigrationFile::description, String.CASE_INSENSITIVE_ORDER)
                .thenComparing(MigrationFile::fileName));
        undo.sort(Comparator.comparing(MigrationFile::version).reversed()
                .thenComparing(MigrationFile::fileName));

        List<MigrationFile> combined = new ArrayList<>(files.size());
        combined.addAll(versioned);
        combined.addAll(repeatable);
        combined.addAll(undo);
        return combined;
    }

    private static String extractFileName(String path) {
        int slash = Math.max(path.lastIndexOf('/'), path.lastIndexOf('\\'));
        return slash >= 0 ? path.substring(slash + 1) : path;
    }

    private static String normalizeDescription(String rawDesc) {
        return rawDesc.replace('_', ' ').trim().replaceAll("\\s+", " ");
    }
}
