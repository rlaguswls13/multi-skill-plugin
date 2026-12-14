package com.msp.http.ndjson;

import org.junit.jupiter.api.Test;

import java.io.StringReader;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class NdjsonStreamCodecTest {

    @Test
    void writesAndReadsMultipleJsonObjects() {
        List<String> input = List.of("{\"id\":1}", "{\"id\":2}", "{\"id\":3}");
        String ndjson = NdjsonStreamCodec.writeToString(input);
        assertEquals("{\"id\":1}\n{\"id\":2}\n{\"id\":3}\n", ndjson);
        assertEquals(input, NdjsonStreamCodec.readAll(ndjson));
    }

    @Test
    void compactsMultiLinePrettyJsonIntoSingleNdjsonLine() {
        String pretty = "{\n  \"a\": 1,\n  \"b\": \"hello\"\n}";
        String ndjson = NdjsonStreamCodec.writeToString(List.of(pretty));
        assertEquals(1, ndjson.split("\n").length);
        assertFalse(ndjson.trim().contains("\n"));
    }

    @Test
    void skipsBlankLinesWhenStreaming() throws Exception {
        String raw = "\n{\"k\":\"v1\"}\r\n\r\n[1,2,3]\n   \n\"text\"\n";
        List<String> out = new ArrayList<>();
        long count = NdjsonStreamCodec.readStream(new StringReader(raw), out::add);
        assertEquals(3L, count);
        assertEquals(List.of("{\"k\":\"v1\"}", "[1,2,3]", "\"text\""), out);
    }

    @Test
    void rejectsMalformedNdjsonLine() {
        assertThrows(IllegalArgumentException.class, () -> NdjsonStreamCodec.readAll("not-json-at-all"));
    }

    @Test
    void rejectsNullItemOnWrite() {
        List<String> list = new ArrayList<>();
        list.add("{\"ok\":true}");
        list.add(null);
        assertThrows(IllegalArgumentException.class, () -> NdjsonStreamCodec.writeToString(list));
    }
}
