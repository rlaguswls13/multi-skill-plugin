package com.msp.cache.taginv;

import org.junit.jupiter.api.Test;

import java.util.Optional;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

class TagInvalidationCacheTest {

    @Test
    void invalidatesAllKeysSharingATag() {
        var cache = new TagInvalidationCache<String, String>();
        cache.put("p:1", "Laptop", "cat:electronics", "brand:acme");
        cache.put("p:2", "Phone", "cat:electronics", "brand:beta");
        cache.put("p:3", "Desk", "cat:furniture");

        int removed = cache.invalidateTag("cat:electronics");
        assertEquals(2, removed);
        assertTrue(cache.get("p:1").isEmpty());
        assertTrue(cache.get("p:2").isEmpty());
        assertEquals(Optional.of("Desk"), cache.get("p:3"));
        assertEquals(1, cache.size());
    }

    @Test
    void rePuttingKeyUpdatesTagAssociationsCleanly() {
        var cache = new TagInvalidationCache<String, String>();
        cache.put("k1", "v1", "old-tag");
        cache.put("k1", "v2", "new-tag");
        assertEquals(Set.of("new-tag"), cache.tagsFor("k1"));
        assertEquals(0, cache.invalidateTag("old-tag"));
        assertEquals(Optional.of("v2"), cache.get("k1"));
    }

    @Test
    void invalidateAnyTagsClearsUnionOfMatchingEntries() {
        var cache = new TagInvalidationCache<String, Integer>();
        cache.put("a", 1, "t1");
        cache.put("b", 2, "t2");
        cache.put("c", 3, "t3");
        assertEquals(2, cache.invalidateAnyTags("t1", "t2"));
        assertEquals(1, cache.size());
        assertEquals(Optional.of(3), cache.get("c"));
    }
}
