package com.msp.text.datrie;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class DoubleArrayTrieTest {

    @Test
    void performsExactMatchAndContainsLookup() {
        DoubleArrayTrie trie = DoubleArrayTrie.build(List.of("app", "apple", "application", "banana"));
        assertEquals(4, trie.size());
        assertTrue(trie.contains("app"));
        assertTrue(trie.contains("apple"));
        assertTrue(trie.contains("banana"));
        assertFalse(trie.contains("appl"));
        assertFalse(trie.contains("cat"));
    }

    @Test
    void performsCommonPrefixSearch() {
        DoubleArrayTrie trie = DoubleArrayTrie.build(List.of("a", "ap", "app", "apple", "apply"));
        assertEquals(List.of("a", "ap", "app", "apple"), trie.commonPrefixSearch("applesauce"));
    }

    @Test
    void supportsKoreanUnicodeDictionary() {
        DoubleArrayTrie trie = DoubleArrayTrie.build(List.of("서울", "서울시", "서울특별시", "부산"));
        assertEquals(List.of("서울", "서울시"), trie.commonPrefixSearch("서울시청"));
        assertTrue(trie.contains("서울특별시"));
        assertFalse(trie.contains("대전"));
    }

    @Test
    void handlesDuplicatesAndEmptyDictionary() {
        DoubleArrayTrie empty = DoubleArrayTrie.build(List.of());
        assertEquals(0, empty.size());
        assertFalse(empty.contains("any"));

        DoubleArrayTrie dedup = DoubleArrayTrie.build(List.of("foo", "foo", "bar"));
        assertEquals(2, dedup.size());
    }

    @Test
    void assignsDistinctSortedIndicesForExactMatch() {
        DoubleArrayTrie trie = DoubleArrayTrie.build(List.of("delta", "alpha", "charlie"));
        assertEquals(0, trie.exactMatch("alpha"));
        assertEquals(1, trie.exactMatch("charlie"));
        assertEquals(2, trie.exactMatch("delta"));
        assertEquals(-1, trie.exactMatch("beta"));
    }
}
