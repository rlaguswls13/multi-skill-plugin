package com.msp.cloud.hclreader;

import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class HclTfvarsReaderTest {

    @Test
    @SuppressWarnings("unchecked")
    void parsesTfvarsPrimitivesListsMapsAndComments() {
        String hcl = """
                # Terraform prod vars
                region = "ap-northeast-2"
                replicas = 3
                enable_tls = true
                zones = ["a", "b", "c"]
                tags = {
                  env = "prod"
                  owner = "platform"
                }
                """;
        var map = HclTfvarsReader.parse(hcl);
        assertEquals("ap-northeast-2", map.get("region"));
        assertEquals(3L, map.get("replicas"));
        assertEquals(true, map.get("enable_tls"));
        assertEquals(List.of("a", "b", "c"), map.get("zones"));
        assertEquals("prod", ((Map<String, Object>) map.get("tags")).get("env"));
    }

    @Test
    void handlesEmptyInput() {
        assertTrue(HclTfvarsReader.parse("# only comment\n").isEmpty());
    }

    @Test
    void rejectsMalformedAssignment() {
        assertThrows(IllegalArgumentException.class, () -> HclTfvarsReader.parse("broken_key"));
    }
}
