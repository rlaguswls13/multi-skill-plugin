package com.msp.cloud.dockerref;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class DockerImageRefParserTest {

    @Test
    void normalizesOfficialShortImageNames() {
        var ref = DockerImageRefParser.parse("nginx");
        assertEquals("docker.io", ref.registry());
        assertEquals("library/nginx", ref.repository());
        assertEquals("latest", ref.tag());
        assertEquals("docker.io/library/nginx:latest", ref.canonicalName());
    }

    @Test
    void parsesCustomRegistryPortTagAndSha256Digest() {
        String digest = "sha256:0123456789abcdef0123456789abcdef0123456789abcdef0123456789abcdef";
        var ref = DockerImageRefParser.parse("gcr.io:5000/my-org/api:2.1.0@" + digest);
        assertEquals("gcr.io:5000", ref.registry());
        assertEquals("my-org/api", ref.repository());
        assertEquals("2.1.0", ref.tag());
        assertEquals(digest, ref.digest());
    }

    @Test
    void rejectsBlankOrInvalidDigest() {
        assertThrows(IllegalArgumentException.class, () -> DockerImageRefParser.parse(""));
        assertThrows(IllegalArgumentException.class, () -> DockerImageRefParser.parse("nginx@bad"));
    }
}
