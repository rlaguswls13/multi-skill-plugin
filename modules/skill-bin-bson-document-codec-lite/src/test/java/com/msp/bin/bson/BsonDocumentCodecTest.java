package com.msp.bin.bson;

import org.junit.jupiter.api.Test;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class BsonDocumentCodecTest {

    @Test
    void roundTripsPrimitivesAndNestedDocuments() {
        Map<String, Object> nested = new LinkedHashMap<>();
        nested.put("city", "Seoul");

        Map<String, Object> doc = new LinkedHashMap<>();
        doc.put("name", "Alice");
        doc.put("age", 30);
        doc.put("balance", 9999999999L);
        doc.put("score", 98.5);
        doc.put("active", true);
        doc.put("note", null);
        doc.put("address", nested);
        doc.put("tags", List.of("java", "bson"));

        byte[] bin = BsonDocumentCodec.encode(doc);
        Map<String, Object> decoded = BsonDocumentCodec.decode(bin);

        assertEquals("Alice", decoded.get("name"));
        assertEquals(30, decoded.get("age"));
        assertEquals(9999999999L, decoded.get("balance"));
        assertEquals(98.5, (Double) decoded.get("score"), 1e-9);
        assertEquals(true, decoded.get("active"));
        assertNull(decoded.get("note"));
        assertEquals(Map.of("city", "Seoul"), decoded.get("address"));
        assertEquals(List.of("java", "bson"), decoded.get("tags"));
    }

    @Test
    void matchesOfficialBsonHelloWorldBytes() {
        // {"hello": "world"} = 16 00 00 00 02 68 65 6c 6c 6f 00 06 00 00 00 77 6f 72 6c 64 00 00
        Map<String, Object> doc = new LinkedHashMap<>();
        doc.put("hello", "world");
        byte[] bin = BsonDocumentCodec.encode(doc);
        assertEquals(22, bin.length);
        assertEquals(22, bin[0]);
        assertEquals(0x02, bin[4]);
        assertEquals(0x00, bin[21]);
    }

    @Test
    void handlesEmptyDocument() {
        byte[] bin = BsonDocumentCodec.encode(Map.of());
        assertArrayEquals(new byte[]{5, 0, 0, 0, 0}, bin);
        assertTrue(BsonDocumentCodec.decode(bin).isEmpty());
    }

    @Test
    void preservesKeyOrderDeterministically() {
        Map<String, Object> doc = new LinkedHashMap<>();
        doc.put("z", 1);
        doc.put("a", 2);
        doc.put("m", 3);
        Map<String, Object> decoded = BsonDocumentCodec.decode(BsonDocumentCodec.encode(doc));
        assertEquals(List.of("z", "a", "m"), List.copyOf(decoded.keySet()));
    }

    @Test
    void rejectsTruncatedOrUnsupportedValues() {
        assertThrows(IllegalArgumentException.class, () -> BsonDocumentCodec.decode(new byte[]{1, 2}));
        assertThrows(IllegalArgumentException.class, () -> BsonDocumentCodec.encode(Map.of("bad", new Object())));
    }
}
