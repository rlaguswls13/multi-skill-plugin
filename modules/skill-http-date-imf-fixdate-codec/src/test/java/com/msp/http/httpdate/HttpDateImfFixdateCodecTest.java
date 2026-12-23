package com.msp.http.httpdate;

import org.junit.jupiter.api.Test;

import java.time.Instant;

import static org.junit.jupiter.api.Assertions.*;

class HttpDateImfFixdateCodecTest {

    @Test
    void formatsAndParsesImfFixdateRoundTrip() {
        Instant t = Instant.parse("1994-11-06T08:49:37Z");
        String formatted = HttpDateImfFixdateCodec.format(t);
        assertEquals("Sun, 06 Nov 1994 08:49:37 GMT", formatted);
        assertEquals(t, HttpDateImfFixdateCodec.parse(formatted));
    }

    @Test
    void parsesLegacyRfc850AndAsctimeFormats() {
        Instant expected = Instant.parse("1994-11-06T08:49:37Z");
        assertEquals(expected, HttpDateImfFixdateCodec.parse("Sunday, 06-Nov-94 08:49:37 GMT"));
        assertEquals(expected, HttpDateImfFixdateCodec.parse("Sun Nov  6 08:49:37 1994"));
    }

    @Test
    void rejectsMalformedHttpDate() {
        assertThrows(IllegalArgumentException.class, () -> HttpDateImfFixdateCodec.parse("not-a-date"));
    }
}
