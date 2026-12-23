package com.msp.dsl.changelog;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Pure Java 21 Keep-a-Changelog Markdown parser and release notes extractor.
 */
public final class SemverChangelogParser {

    private static final Pattern RELEASE_HEADER = Pattern.compile("^##\\s+\\[([^\\]]+)](?:\\s+-\\s+(\\d{4}-\\d{2}-\\d{2}))?.*$");
    private static final Pattern CATEGORY_HEADER = Pattern.compile("^###\\s+(.+)$");

    public record ReleaseSection(String version, String date, Map<String, List<String>> changesByCategory) {
    }

    private SemverChangelogParser() {
    }

    public static List<ReleaseSection> parse(String markdown) {
        Objects.requireNonNull(markdown, "markdown must not be null");
        List<ReleaseSection> releases = new ArrayList<>();
        String currentVersion = null;
        String currentDate = null;
        Map<String, List<String>> currentChanges = null;
        String currentCategory = null;

        for (String raw : markdown.replace("\r\n", "\n").split("\n")) {
            String line = raw.trim();
            Matcher rm = RELEASE_HEADER.matcher(line);
            if (rm.matches()) {
                if (currentVersion != null) {
                    releases.add(freeze(currentVersion, currentDate, currentChanges));
                }
                currentVersion = rm.group(1).trim();
                currentDate = rm.group(2);
                currentChanges = new LinkedHashMap<>();
                currentCategory = null;
                continue;
            }
            if (currentVersion == null) continue;
            Matcher cm = CATEGORY_HEADER.matcher(line);
            if (cm.matches()) {
                currentCategory = cm.group(1).trim();
                currentChanges.computeIfAbsent(currentCategory, k -> new ArrayList<>());
            } else if ((line.startsWith("- ") || line.startsWith("* ")) && currentCategory != null) {
                currentChanges.get(currentCategory).add(line.substring(2).trim());
            }
        }
        if (currentVersion != null) {
            releases.add(freeze(currentVersion, currentDate, currentChanges));
        }
        return List.copyOf(releases);
    }

    public static Optional<ReleaseSection> findVersion(String markdown, String version) {
        return parse(markdown).stream().filter(r -> r.version().equals(version)).findFirst();
    }

    private static ReleaseSection freeze(String version, String date, Map<String, List<String>> map) {
        Map<String, List<String>> copy = new LinkedHashMap<>();
        map.forEach((k, v) -> copy.put(k, List.copyOf(v)));
        return new ReleaseSection(version, date, Collections.unmodifiableMap(copy));
    }
}
