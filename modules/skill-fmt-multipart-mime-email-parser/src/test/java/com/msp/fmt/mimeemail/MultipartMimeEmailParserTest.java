package com.msp.fmt.mimeemail;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class MultipartMimeEmailParserTest {

    @Test
    void parsesMultipartAlternativeEmailIntoParts() {
        String raw = "From: a@example.com\r\n"
                + "Subject: Report\r\n"
                + "Content-Type: multipart/alternative; boundary=\"BND1\"\r\n\r\n"
                + "--BND1\r\nContent-Type: text/plain\r\n\r\nHello plain\r\n"
                + "--BND1\r\nContent-Type: text/html\r\n\r\n<b>Hello</b>\r\n"
                + "--BND1--\r\n";
        var msg = MultipartMimeEmailParser.parse(raw);
        assertEquals("Report", msg.headers().get("subject"));
        assertEquals(2, msg.parts().size());
        assertEquals("text/plain", msg.parts().get(0).contentType());
        assertEquals("Hello plain", msg.parts().get(0).body());
        assertEquals("<b>Hello</b>", msg.parts().get(1).body());
    }

    @Test
    void parsesSinglePartEmailWithoutBoundary() {
        var msg = MultipartMimeEmailParser.parse("Subject: Hi\n\nBody text");
        assertEquals(1, msg.parts().size());
        assertEquals("Body text", msg.parts().get(0).body());
    }

    @Test
    void unfoldsMultiLineHeaders() {
        var msg = MultipartMimeEmailParser.parse("Subject: Long\n  Title\n\nHi");
        assertEquals("Long Title", msg.headers().get("subject"));
    }
}
