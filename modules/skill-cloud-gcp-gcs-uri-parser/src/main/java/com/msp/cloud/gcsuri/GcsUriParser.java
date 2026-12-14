package com.msp.cloud.gcsuri;

import java.util.Objects;

/**
 * Parses and builds Google Cloud Storage URIs in {@code gs://bucket/object} and
 * {@code https://storage.googleapis.com/bucket/object} formats with bucket name validation.
 */
public final class GcsUriParser {

    public record GcsLocation(String bucket, String objectPath) {
        public GcsLocation {
            Objects.requireNonNull(bucket, "bucket");
            if (!bucket.matches("^[a-z0-9][a-z0-9._-]{1,61}[a-z0-9]$")) {
                throw new IllegalArgumentException("Invalid GCS bucket name: " + bucket);
            }
            objectPath = objectPath == null ? "" : objectPath;
        }

        public String toGsUri() {
            return objectPath.isEmpty() ? "gs://" + bucket : "gs://" + bucket + "/" + objectPath;
        }

        public String toHttpsUrl() {
            return objectPath.isEmpty()
                    ? "https://storage.googleapis.com/" + bucket
                    : "https://storage.googleapis.com/" + bucket + "/" + objectPath;
        }
    }

    private GcsUriParser() {}

    public static GcsLocation parse(String uri) {
        Objects.requireNonNull(uri, "uri");
        String trimmed = uri.trim();
        String rest;
        if (trimmed.startsWith("gs://")) {
            rest = trimmed.substring(5);
        } else if (trimmed.startsWith("https://storage.googleapis.com/")) {
            rest = trimmed.substring("https://storage.googleapis.com/".length());
        } else {
            throw new IllegalArgumentException("Unsupported GCS URI scheme: " + uri);
        }
        int slash = rest.indexOf('/');
        if (slash < 0) return new GcsLocation(rest, "");
        return new GcsLocation(rest.substring(0, slash), rest.substring(slash + 1));
    }
}
