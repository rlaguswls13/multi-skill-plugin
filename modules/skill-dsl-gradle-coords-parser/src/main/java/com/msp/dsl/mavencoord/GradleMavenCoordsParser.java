package com.msp.dsl.mavencoord;

import java.util.Objects;

/**
 * Pure Java 21 Gradle/Maven coordinate parser supporting group:artifact[:version][:classifier][@ext].
 */
public final class GradleMavenCoordsParser {

    public record Coords(String group, String artifact, String version, String classifier, String extension) {
        public String toGav() {
            StringBuilder sb = new StringBuilder(group).append(':').append(artifact);
            if (!version.isEmpty()) sb.append(':').append(version);
            if (!classifier.isEmpty()) sb.append(':').append(classifier);
            if (!"jar".equals(extension) && !extension.isEmpty()) sb.append('@').append(extension);
            return sb.toString();
        }

        public String toRepositoryPath() {
            String gPath = group.replace('.', '/');
            String file = artifact + (version.isEmpty() ? "" : "-" + version)
                    + (classifier.isEmpty() ? "" : "-" + classifier) + "." + extension;
            return gPath + "/" + artifact + "/" + version + "/" + file;
        }
    }

    private GradleMavenCoordsParser() {
    }

    public static Coords parse(String notation) {
        Objects.requireNonNull(notation, "notation must not be null");
        String s = notation.trim();
        String ext = "jar";
        int at = s.indexOf('@');
        if (at >= 0) {
            ext = s.substring(at + 1).trim();
            s = s.substring(0, at);
        }
        String[] parts = s.split(":", -1);
        if (parts.length < 2 || parts.length > 4 || parts[0].isBlank() || parts[1].isBlank()) {
            throw new IllegalArgumentException("Invalid Maven/Gradle coordinates: " + notation);
        }
        String version = parts.length >= 3 ? parts[2].trim() : "";
        String classifier = parts.length == 4 ? parts[3].trim() : "";
        return new Coords(parts[0].trim(), parts[1].trim(), version, classifier, ext);
    }
}
