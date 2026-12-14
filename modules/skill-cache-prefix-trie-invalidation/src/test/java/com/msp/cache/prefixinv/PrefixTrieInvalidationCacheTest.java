package com.msp.cache.prefixinv;

import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;

class PrefixTrieInvalidationCacheTest {

    @Test
    void invalidatesSubtreeByNamespacePrefix() {
        var cache = new PrefixTrieInvalidationCache<String>();
        cache.put("tenant:kr:orders:1", "o1");
        cache.put("tenant:kr:orders:2", "o2");
        cache.put("tenant:kr:users:1", "u1");
        cache.put("tenant:us:orders:1", "o3");

        assertEquals(2, cache.invalidatePrefix("tenant:kr:orders:"));
        assertTrue(cache.get("tenant:kr:orders:1").isEmpty());
        assertEquals(Optional.of("u1"), cache.get("tenant:kr:users:1"));
        assertEquals(Optional.of("o3"), cache.get("tenant:us:orders:1"));
        assertEquals(2, cache.size());
    }

    @Test
    void listsMatchingKeysUnderPrefix() {
        var cache = new PrefixTrieInvalidationCache<Integer>();
        cache.put("cfg:db:host", 1);
        cache.put("cfg:db:port", 2);
        cache.put("cfg:cache:ttl", 3);
        assertEquals(List.of("cfg:db:host", "cfg:db:port"), cache.keysWithPrefix("cfg:db:"));
    }

    @Test
    void emptyPrefixClearsEntireCache() {
        var cache = new PrefixTrieInvalidationCache<String>();
        cache.put("a", "1");
        cache.put("b", "2");
        assertEquals(2, cache.invalidatePrefix(""));
        assertEquals(0, cache.size());
    }
}
