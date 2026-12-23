package com.msp.ds.pathtrie;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class WildcardPathTrieIndexTest {

    @Test
    void prefersExactOverWildcardAndCatchAll() {
        var trie = new WildcardPathTrieIndex<String>()
                .register("/api/**", "catchall")
                .register("/api/*/info", "wild")
                .register("/api/v1/info", "exact");
        assertEquals("exact", trie.match("/api/v1/info").orElseThrow());
        assertEquals("wild", trie.match("/api/v2/info").orElseThrow());
        assertEquals("catchall", trie.match("/api/v2/orders/99").orElseThrow());
    }

    @Test
    void returnsEmptyWhenNoPatternMatches() {
        var trie = new WildcardPathTrieIndex<String>().register("/users/*", "u");
        assertTrue(trie.match("/orders/1").isEmpty());
    }

    @Test
    void matchesRootPath() {
        var trie = new WildcardPathTrieIndex<String>().register("/", "root");
        assertEquals("root", trie.match("/").orElseThrow());
    }
}
