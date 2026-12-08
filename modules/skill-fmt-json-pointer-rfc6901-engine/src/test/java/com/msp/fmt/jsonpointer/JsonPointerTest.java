package com.msp.fmt.jsonpointer;

import org.junit.jupiter.api.Test;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;

class JsonPointerTest {

    private static Map<String, Object> rfc6901ExampleDocument() {
        Map<String, Object> doc = new LinkedHashMap<>();
        doc.put("foo", List.of("bar", "baz"));
        doc.put("", 0);
        doc.put("a/b", 1);
        doc.put("c%d", 2);
        doc.put("e^f", 3);
        doc.put("g|h", 4);
        doc.put("i\\j", 5);
        doc.put("k\"l", 6);
        doc.put(" ", 7);
        doc.put("m~n", 8);
        return doc;
    }

    @Test
    void evaluatesAllRfc6901Section5Vectors() {
        Map<String, Object> doc = rfc6901ExampleDocument();

        assertEquals(Optional.of(doc), JsonPointer.evaluate(doc, ""));
        assertEquals(Optional.of(List.of("bar", "baz")), JsonPointer.evaluate(doc, "/foo"));
        assertEquals(Optional.of("bar"), JsonPointer.evaluate(doc, "/foo/0"));
        assertEquals(Optional.of(0), JsonPointer.evaluate(doc, "/"));
        assertEquals(Optional.of(1), JsonPointer.evaluate(doc, "/a~1b"));
        assertEquals(Optional.of(2), JsonPointer.evaluate(doc, "/c%d"));
        assertEquals(Optional.of(3), JsonPointer.evaluate(doc, "/e^f"));
        assertEquals(Optional.of(4), JsonPointer.evaluate(doc, "/g|h"));
        assertEquals(Optional.of(5), JsonPointer.evaluate(doc, "/i\\j"));
        assertEquals(Optional.of(6), JsonPointer.evaluate(doc, "/k\"l"));
        assertEquals(Optional.of(7), JsonPointer.evaluate(doc, "/ "));
        assertEquals(Optional.of(8), JsonPointer.evaluate(doc, "/m~0n"));
    }

    @Test
    void unescapesTilde01AsLiteralTilde1NotSlash() {
        JsonPointer ptr = JsonPointer.compile("/~01");
        assertEquals(List.of("~1"), ptr.tokens());
        assertEquals("/~01", ptr.toPointerString());

        Map<String, Object> doc = Map.of("~1", "hit", "/", "wrong");
        assertEquals(Optional.of("hit"), ptr.evaluate(doc));
    }

    @Test
    void setsValuesInMapsAndListsIncludingDashAppendWithoutMutation() {
        Map<String, Object> doc = rfc6901ExampleDocument();

        Object updated1 = JsonPointer.set(doc, "/foo/1", "qux");
        assertEquals(Optional.of("qux"), JsonPointer.evaluate(updated1, "/foo/1"));
        assertEquals(Optional.of("baz"), JsonPointer.evaluate(doc, "/foo/1")); // immutable

        Object updated2 = JsonPointer.set(updated1, "/foo/-", "appended");
        assertEquals(Optional.of(List.of("bar", "qux", "appended")), JsonPointer.evaluate(updated2, "/foo"));

        Object updated3 = JsonPointer.set(updated2, "/a~1b", 99);
        assertEquals(Optional.of(99), JsonPointer.evaluate(updated3, "/a~1b"));
    }

    @Test
    void removesObjectKeysAndArrayElementsImmutably() {
        Map<String, Object> doc = rfc6901ExampleDocument();

        Object removedKey = JsonPointer.remove(doc, "/m~0n");
        assertFalse(JsonPointer.compile("/m~0n").exists(removedKey));
        assertTrue(JsonPointer.compile("/m~0n").exists(doc));

        Object removedElem = JsonPointer.remove(doc, "/foo/0");
        assertEquals(Optional.of(List.of("baz")), JsonPointer.evaluate(removedElem, "/foo"));
    }

    @Test
    void buildsEscapedPointerFromRawTokens() {
        JsonPointer ptr = JsonPointer.of("users", "a/b", "m~n", "0");
        assertEquals("/users/a~1b/m~0n/0", ptr.toPointerString());
        assertEquals(ptr, JsonPointer.compile(ptr.toPointerString()));
    }

    @Test
    void rejectsMalformedPointersAndLeadingZeroArrayIndices() {
        assertThrows(JsonPointerException.class, () -> JsonPointer.compile("no-leading-slash"));
        assertThrows(JsonPointerException.class, () -> JsonPointer.compile("/bad~2escape"));
        assertThrows(JsonPointerException.class, () -> JsonPointer.compile("/trailing~"));

        Map<String, Object> doc = rfc6901ExampleDocument();
        assertEquals(Optional.empty(), JsonPointer.evaluate(doc, "/foo/01"));
        assertThrows(JsonPointerException.class, () -> JsonPointer.compile("/foo/01").getOrThrow(doc));
        assertThrows(JsonPointerException.class, () -> JsonPointer.remove(doc, ""));
        assertThrows(JsonPointerException.class, () -> JsonPointer.remove(doc, "/nonexistent"));
    }
}
