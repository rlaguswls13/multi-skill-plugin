package com.msp.cloud.gcsuri;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class GcsUriParserTest {

    @Test
    void parsesGsAndHttpsStorageUris() {
        var gs = GcsUriParser.parse("gs://my-bucket-01/data/2026/report.parquet");
        assertEquals("my-bucket-01", gs.bucket());
        assertEquals("data/2026/report.parquet", gs.objectPath());
        assertEquals("https://storage.googleapis.com/my-bucket-01/data/2026/report.parquet", gs.toHttpsUrl());

        var https = GcsUriParser.parse("https://storage.googleapis.com/my-bucket-01/a/b.txt");
        assertEquals("gs://my-bucket-01/a/b.txt", https.toGsUri());
    }

    @Test
    void supportsBucketOnlyUri() {
        var loc = GcsUriParser.parse("gs://raw-logs");
        assertEquals("raw-logs", loc.bucket());
        assertEquals("", loc.objectPath());
        assertEquals("gs://raw-logs", loc.toGsUri());
    }

    @Test
    void rejectsInvalidSchemeOrBucketName() {
        assertThrows(IllegalArgumentException.class, () -> GcsUriParser.parse("s3://bucket/key"));
        assertThrows(IllegalArgumentException.class, () -> GcsUriParser.parse("gs://INVALID_BUCKET/a"));
    }
}
