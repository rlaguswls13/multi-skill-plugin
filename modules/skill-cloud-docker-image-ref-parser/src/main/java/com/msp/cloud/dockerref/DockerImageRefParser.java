package com.msp.cloud.dockerref;

import java.util.Objects;

/**
 * Parses and normalizes Docker / OCI image references into {@code registry}, {@code repository},
 * {@code tag}, and optional {@code digest} ({@code sha256:...}) following Docker distribution conventions.
 */
public final class DockerImageRefParser {

    public static final String DEFAULT_REGISTRY = "docker.io";

    public record ImageRef(String registry, String repository, String tag, String digest) {
        public String canonicalName() {
            StringBuilder sb = new StringBuilder(registry).append('/').append(repository);
            if (tag != null && !tag.isEmpty()) sb.append(':').append(tag);
            if (digest != null && !digest.isEmpty()) sb.append('@').append(digest);
            return sb.toString();
        }
    }

    private DockerImageRefParser() {}

    public static ImageRef parse(String reference) {
        Objects.requireNonNull(reference, "reference");
        String s = reference.trim();
        if (s.isEmpty()) throw new IllegalArgumentException("Image reference must not be blank");

        String digest = null;
        int atIdx = s.indexOf('@');
        if (atIdx >= 0) {
            digest = s.substring(atIdx + 1);
            s = s.substring(0, atIdx);
            if (!digest.matches("^[a-z0-9]+:[a-fA-F0-9]{32,}$")) {
                throw new IllegalArgumentException("Invalid OCI digest: " + digest);
            }
        }

        String tag = null;
        int lastSlash = s.lastIndexOf('/');
        int lastColon = s.lastIndexOf(':');
        if (lastColon > lastSlash) {
            tag = s.substring(lastColon + 1);
            s = s.substring(0, lastColon);
        }
        if (tag == null && digest == null) {
            tag = "latest";
        }

        String registry;
        String repository;
        int firstSlash = s.indexOf('/');
        if (firstSlash < 0) {
            registry = DEFAULT_REGISTRY;
            repository = "library/" + s;
        } else {
            String firstSeg = s.substring(0, firstSlash);
            if (firstSeg.contains(".") || firstSeg.contains(":") || firstSeg.equals("localhost")) {
                registry = firstSeg;
                repository = s.substring(firstSlash + 1);
            } else {
                registry = DEFAULT_REGISTRY;
                repository = s;
            }
        }
        if (repository.isEmpty()) throw new IllegalArgumentException("Empty repository name");
        return new ImageRef(registry, repository, tag, digest);
    }
}
