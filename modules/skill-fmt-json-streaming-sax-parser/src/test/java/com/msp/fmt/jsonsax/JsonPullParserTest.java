package com.msp.fmt.jsonsax;

import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.io.Reader;
import java.io.StringReader;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicLong;

import static org.junit.jupiter.api.Assertions.*;

class JsonPullParserTest {

    @Test
    void streamsAllNineEventTypesInOrder() throws IOException {
        String json = """
                {
                  "name": "msp",
                  "count": 42,
                  "ratio": -3.14e+2,
                  "active": true,
                  "deleted": false,
                  "meta": null,
                  "items": [1, "two"]
                }
                """;
        List<JsonEvent> events = JsonPullParser.readAll(new StringReader(json));
        List<JsonEventType> types = events.stream().map(JsonEvent::type).toList();
        assertEquals(List.of(
                JsonEventType.START_OBJECT,
                JsonEventType.KEY, JsonEventType.STRING,
                JsonEventType.KEY, JsonEventType.NUMBER,
                JsonEventType.KEY, JsonEventType.NUMBER,
                JsonEventType.KEY, JsonEventType.BOOLEAN,
                JsonEventType.KEY, JsonEventType.BOOLEAN,
                JsonEventType.KEY, JsonEventType.NULL,
                JsonEventType.KEY, JsonEventType.START_ARRAY,
                JsonEventType.NUMBER, JsonEventType.STRING,
                JsonEventType.END_ARRAY,
                JsonEventType.END_OBJECT
        ), types);
        assertEquals("msp", events.get(2).asString());
        assertEquals(42L, events.get(4).asLong());
        assertEquals(-314.0, events.get(6).asDouble(), 1e-9);
        assertTrue(events.get(8).asBoolean());
        assertFalse(events.get(10).asBoolean());
    }

    @Test
    void pushesEventsToSaxHandlerWithUnicodeEscapes() {
        List<String> log = new ArrayList<>();
        JsonPullParser.parse("{\"emoji\":\"\\uD83D\\uDE00\",\"empty\":[]}", new JsonSaxHandler() {
            @Override
            public void onKey(String key) {
                log.add("K:" + key);
            }

            @Override
            public void onString(String value) {
                log.add("S:" + value);
            }

            @Override
            public void onStartArray() {
                log.add("[");
            }

            @Override
            public void onEndArray() {
                log.add("]");
            }
        });
        assertEquals(List.of("K:emoji", "S:\uD83D\uDE00", "K:empty", "[", "]"), log);
    }

    @Test
    void streamsLargeSyntheticArrayWithConstantMemory() throws IOException {
        // Synthetic Reader generating 50,000 JSON objects on the fly without allocating the whole string
        final int totalRecords = 50_000;
        Reader synthetic = new Reader() {
            private int index = -1;
            private String current = "[";
            private int offset = 0;

            @Override
            public int read(char[] cbuf, int off, int len) {
                if (current == null) {
                    return -1;
                }
                int written = 0;
                while (written < len) {
                    if (offset >= current.length()) {
                        index++;
                        if (index < totalRecords) {
                            current = (index > 0 ? "," : "") + "{\"id\":" + index + "}";
                            offset = 0;
                        } else if (index == totalRecords) {
                            current = "]";
                            offset = 0;
                        } else {
                            current = null;
                            break;
                        }
                    }
                    int copy = Math.min(len - written, current.length() - offset);
                    current.getChars(offset, offset + copy, cbuf, off + written);
                    offset += copy;
                    written += copy;
                }
                return written == 0 ? -1 : written;
            }

            @Override
            public void close() {}
        };

        AtomicInteger count = new AtomicInteger();
        AtomicLong sum = new AtomicLong();
        JsonPullParser.parse(synthetic, new JsonSaxHandler() {
            @Override
            public void onNumber(String rawNumber) {
                count.incrementAndGet();
                sum.addAndGet(Long.parseLong(rawNumber));
            }
        });

        assertEquals(totalRecords, count.get());
        assertEquals((long) totalRecords * (totalRecords - 1) / 2, sum.get());
    }

    @Test
    void rejectsTrailingCommasLeadingZerosAndTrailingGarbage() {
        assertThrows(JsonSaxException.class, () -> JsonPullParser.parse("[1, 2,]", new JsonSaxHandler() {}));
        assertThrows(JsonSaxException.class, () -> JsonPullParser.parse("{\"a\": 01}", new JsonSaxHandler() {}));
        assertThrows(JsonSaxException.class, () -> JsonPullParser.parse("{} {}", new JsonSaxHandler() {}));
        assertThrows(JsonSaxException.class, () -> JsonPullParser.parse("", new JsonSaxHandler() {}));
    }

    @Test
    void enforcesMaxNestingDepth() {
        assertThrows(JsonSaxException.class, () -> {
            try (JsonPullParser parser = new JsonPullParser(new StringReader("[[[1]]]"), 2)) {
                while (parser.hasNext()) {
                    parser.next();
                }
            }
        });
    }
}
