package com.msp.fmt.proto3;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class Proto3ParserLiteTest {

    @Test
    void parsesSyntaxPackageMessagesAndFields() {
        String proto = """
                syntax = "proto3";
                package com.msp.orders;

                // Order model
                message Order {
                  string id = 1;
                  repeated string tags = 2;
                  optional int64 amount_cents = 3;
                }
                """;
        var file = Proto3ParserLite.parse(proto);
        assertEquals("proto3", file.syntax());
        assertEquals("com.msp.orders", file.packageName());
        assertEquals(1, file.messages().size());
        var msg = file.messages().get(0);
        assertEquals("Order", msg.name());
        assertEquals(3, msg.fields().size());
        assertEquals("repeated", msg.fields().get(1).label());
        assertEquals(3, msg.fields().get(2).tag());
    }

    @Test
    void parsesMultipleMessages() {
        String proto = "syntax = \"proto3\"; message A { int32 x = 1; } message B { string y = 2; }";
        assertEquals(2, Proto3ParserLite.parse(proto).messages().size());
    }

    @Test
    void rejectsBlankSource() {
        assertThrows(IllegalArgumentException.class, () -> Proto3ParserLite.parse("  "));
    }
}
