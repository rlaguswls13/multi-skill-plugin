package com.msp.http.baggage;

import org.junit.jupiter.api.Test;

import java.util.LinkedHashMap;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class W3cBaggageCodecTest {

    @Test
    void parsesAndSerializesWithPropertiesAndPercentEncoding() {
        String header = "userId=alice%20kim;tier=gold;verified,tenant=acme-1";
        Map<String, W3cBaggageCodec.BaggageEntry> parsed = W3cBaggageCodec.parse(header);

        assertEquals(2, parsed.size());
        assertEquals("alice kim", parsed.get("userId").value());
        assertEquals("gold", parsed.get("userId").properties().get("tier"));
        assertEquals("", parsed.get("userId").properties().get("verified"));
        assertEquals("acme-1", parsed.get("tenant").value());

        String serialized = W3cBaggageCodec.serialize(parsed);
        assertEquals(header, serialized);
    }

    @Test
    void handlesBlankAndMalformedMembersGracefully() {
        assertTrue(W3cBaggageCodec.parse("").isEmpty());
        assertTrue(W3cBaggageCodec.parse(null).isEmpty());
        var parsed = W3cBaggageCodec.parse("broken,k=v,,=noKey");
        assertEquals(1, parsed.size());
        assertEquals("v", parsed.get("k").value());
    }

    @Test
    void roundTripsSpecialCharacters() {
        Map<String, W3cBaggageCodec.BaggageEntry> map = new LinkedHashMap<>();
        map.put("region", W3cBaggageCodec.BaggageEntry.of("ap-northeast-2/seoul"));
        String encoded = W3cBaggageCodec.serialize(map);
        assertFalse(encoded.contains(" "));
        assertEquals("ap-northeast-2/seoul", W3cBaggageCodec.parse(encoded).get("region").value());
    }
}
