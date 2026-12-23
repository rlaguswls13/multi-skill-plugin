package com.msp.dsl.nginxconf;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class NginxConfBlockParserTest {

    @Test
    void parsesNestedServerAndLocationBlocks() {
        String conf = """
                # main config
                worker_processes auto;
                server {
                    listen 443 ssl;
                    server_name "api.example.com";
                    location /v1/ {
                        proxy_pass http://backend:8080;
                    }
                }
                """;
        var root = NginxConfBlockParser.parse(conf);
        assertEquals(List.of("auto"), root.findByName("worker_processes").get(0).args());
        var server = root.findByName("server").get(0);
        assertTrue(server.isBlock());
        assertEquals(List.of("api.example.com"), server.findByName("server_name").get(0).args());
        var loc = server.findByName("location").get(0);
        assertEquals(List.of("/v1/"), loc.args());
        assertEquals(List.of("http://backend:8080"), loc.findByName("proxy_pass").get(0).args());
    }

    @Test
    void rejectsUnclosedBraceAndMissingSemicolon() {
        assertThrows(IllegalArgumentException.class, () -> NginxConfBlockParser.parse("server { listen 80;"));
        assertThrows(IllegalArgumentException.class, () -> NginxConfBlockParser.parse("server { listen 80 }"));
    }

    @Test
    void rejectsUnexpectedClosingBrace() {
        assertThrows(IllegalArgumentException.class, () -> NginxConfBlockParser.parse("listen 80; }"));
    }
}
