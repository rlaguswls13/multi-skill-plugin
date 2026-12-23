package com.msp.dsl.sshconfig;

import org.junit.jupiter.api.Test;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class SshConfigHostResolverTest {

    private static final String CONFIG = """
            Host prod-db
              HostName 10.0.1.50
              User dba

            Host prod-* !prod-db
              User ops

            Host *
              Port 2222
              User default-user
            """;

    @Test
    void appliesFirstMatchWinsSemantics() {
        var resolver = SshConfigHostResolver.parse(CONFIG);
        Map<String, String> opts = resolver.resolve("prod-db");
        assertEquals("10.0.1.50", opts.get("hostname"));
        assertEquals("dba", opts.get("user"));
        assertEquals("2222", opts.get("port"));
    }

    @Test
    void matchesWildcardAndNegatedPatterns() {
        var resolver = SshConfigHostResolver.parse(CONFIG);
        assertEquals("ops", resolver.resolve("prod-web").get("user"));
        assertEquals("default-user", resolver.resolve("staging-web").get("user"));
    }

    @Test
    void returnsEmptyMapWhenNoHostMatches() {
        var resolver = SshConfigHostResolver.parse("Host only-me\n  User alice\n");
        assertTrue(resolver.resolve("other").isEmpty());
    }
}
