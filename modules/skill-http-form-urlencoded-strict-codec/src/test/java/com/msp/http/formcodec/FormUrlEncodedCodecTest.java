package com.msp.http.formcodec;

import org.junit.jupiter.api.Test;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class FormUrlEncodedCodecTest {

    @Test
    void roundTripsMultiValuedUtf8FormParameters() {
        Map<String, List<String>> params = new LinkedHashMap<>();
        params.put("q", List.of("hello world", "한글 테스트"));
        params.put("tag", List.of("a&b=c"));

        String encoded = FormUrlEncodedCodec.encode(params);
        assertEquals("q=hello+world&q=%ED%95%9C%EA%B8%80+%ED%85%8C%EC%8A%A4%ED%8A%B8&tag=a%26b%3Dc", encoded);
        assertEquals(params, FormUrlEncodedCodec.decode(encoded));
    }

    @Test
    void rejectsMalformedPercentEscapesAndEmptyPairs() {
        assertThrows(IllegalArgumentException.class, () -> FormUrlEncodedCodec.decode("a=%2"));
        assertThrows(IllegalArgumentException.class, () -> FormUrlEncodedCodec.decode("a=%ZZ"));
        assertThrows(IllegalArgumentException.class, () -> FormUrlEncodedCodec.decode("a=1&&b=2"));
    }

    @Test
    void handlesEmptyBodyAndSingleMapHelper() {
        assertTrue(FormUrlEncodedCodec.decode("").isEmpty());
        assertEquals("k=v+1", FormUrlEncodedCodec.encodeSingle(Map.of("k", "v 1")));
    }
}
