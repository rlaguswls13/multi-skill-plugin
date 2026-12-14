package com.msp.bin.ubjson;

import org.junit.jupiter.api.Test;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class UbjsonCodecTest {

    @Test
    void roundTripsComplexNestedObjectAndArray() {
        Map<String, Object> obj = new LinkedHashMap<>();
        obj.put("title", "UBJSON 한글");
        obj.put("count", 42);
        obj.put("big", 1234567890123L);
        obj.put("pi", 3.14159);
        obj.put("ok", true);
        obj.put("empty", null);
        obj.put("list", List.of(1, "two", false));

        byte[] bin = UbjsonCodec.encode(obj);
        @SuppressWarnings("unchecked")
        Map<String, Object> decoded = (Map<String, Object>) UbjsonCodec.decode(bin);

        assertEquals("UBJSON 한글", decoded.get("title"));
        assertEquals(42, decoded.get("count"));
        assertEquals(1234567890123L, decoded.get("big"));
        assertEquals(3.14159, (Double) decoded.get("pi"), 1e-9);
        assertEquals(true, decoded.get("ok"));
        assertNull(decoded.get("empty"));
        assertEquals(List.of(1, "two", false), decoded.get("list"));
    }

    @Test
    void encodesNullAndBooleansAsSingleMarkers() {
        assertArrayEquals(new byte[]{'Z'}, UbjsonCodec.encode(null));
        assertArrayEquals(new byte[]{'T'}, UbjsonCodec.encode(true));
        assertArrayEquals(new byte[]{'F'}, UbjsonCodec.encode(false));
    }

    @Test
    void handlesEmptyArrayAndEmptyObject() {
        assertEquals(List.of(), UbjsonCodec.decode(UbjsonCodec.encode(List.of())));
        assertEquals(Map.of(), UbjsonCodec.decode(UbjsonCodec.encode(Map.of())));
    }

    @Test
    void rejectsUnknownMarkerAndUnterminatedContainer() {
        assertThrows(IllegalArgumentException.class, () -> UbjsonCodec.decode(new byte[]{'?'}));
        assertThrows(IllegalArgumentException.class, () -> UbjsonCodec.decode(new byte[]{'[', 'T'}));
    }

    @Test
    void rejectsUnsupportedJavaType() {
        assertThrows(IllegalArgumentException.class, () -> UbjsonCodec.encode(new Object()));
    }
}
