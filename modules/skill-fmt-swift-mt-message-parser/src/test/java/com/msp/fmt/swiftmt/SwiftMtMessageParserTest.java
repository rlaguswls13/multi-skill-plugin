package com.msp.fmt.swiftmt;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class SwiftMtMessageParserTest {

    private static final String SAMPLE_MT103 =
            "{1:F01BANKBEBBAXXX0000000000}{2:I103BANKDEFFXXXXN}{4:\n"
            + ":20:REF123456\n"
            + ":32A:260115USD1000,50\n"
            + ":50K:/12345678\n"
            + "ACME CORP\n"
            + "SEOUL KR\n"
            + ":71A:SHA\n"
            + "-}{5:{CHK:ABCDEF123456}}";

    @Test
    void parsesBlocksAndSingleLineTags() {
        SwiftMtMessageParser.SwiftMessage msg = SwiftMtMessageParser.parse(SAMPLE_MT103);
        assertEquals("F01BANKBEBBAXXX0000000000", msg.block(1).orElseThrow());
        assertEquals("I103BANKDEFFXXXXN", msg.block(2).orElseThrow());
        assertEquals("REF123456", msg.firstField("20").orElseThrow());
        assertEquals("260115USD1000,50", msg.firstField("32A").orElseThrow());
        assertEquals("SHA", msg.firstField("71A").orElseThrow());
    }

    @Test
    void parsesMultilineTagValues() {
        SwiftMtMessageParser.SwiftMessage msg = SwiftMtMessageParser.parse(SAMPLE_MT103);
        String orderingCustomer = msg.firstField("50K").orElseThrow();
        assertTrue(orderingCustomer.contains("ACME CORP"));
        assertTrue(orderingCustomer.contains("SEOUL KR"));
    }

    @Test
    void supportsRepeatedTagsLikeMt940StatementLines() {
        String mt940 = "{4:\n:61:260115D100,00\n:61:260116C250,00\n-}";
        SwiftMtMessageParser.SwiftMessage msg = SwiftMtMessageParser.parse(mt940);
        assertEquals(2, msg.allFields("61").size());
        assertEquals("260116C250,00", msg.allFields("61").get(1));
    }
}
