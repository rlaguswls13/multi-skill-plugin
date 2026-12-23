package com.msp.cloud.buildinfo;

import org.junit.jupiter.api.Test;

import java.util.Properties;

import static org.junit.jupiter.api.Assertions.assertEquals;

class BuildInfoGitMetadataTest {

    @Test
    void roundTripsPropertiesAndComputesShortCommit() {
        var meta = new BuildInfoGitMetadata("api", "3.0.0", "abcdef1234567890", "main", "2026-12-23T00:00:00Z");
        assertEquals("abcdef1", meta.shortCommit());
        assertEquals(meta, BuildInfoGitMetadata.fromProperties(meta.toProperties()));
    }

    @Test
    void usesDefaultsForMissingProperties() {
        var meta = BuildInfoGitMetadata.fromProperties(new Properties());
        assertEquals("unknown", meta.appName());
        assertEquals("0.0.0", meta.version());
    }

    @Test
    void keepsShortCommitUnchanged() {
        var meta = new BuildInfoGitMetadata("app", "1.0", "abc", "dev", "");
        assertEquals("abc", meta.shortCommit());
    }
}
