package com.msp.fmt.hl7v2;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class Hl7V2PipeMessageParserTest {

    private static final String SAMPLE =
            "MSH|^~\\&|HIS|HOSP|LAB|HOSP|202601151200||ADT^A01|MSG001|P|2.5\r"
            + "PID|1||P12345||KIM^MINJI||19900512|F\r"
            + "OBX|1|NM|HR||72|bpm\r"
            + "OBX|2|NM|BP||120/80|mmHg";

    @Test
    void parsesMshHeaderWithStandardIndexing() {
        Hl7V2PipeMessageParser.Hl7Message msg = Hl7V2PipeMessageParser.parse(SAMPLE);
        assertEquals("|", msg.getField("MSH", 1).orElseThrow());
        assertEquals("^~\\&", msg.getField("MSH", 2).orElseThrow());
        assertEquals("ADT^A01", msg.getField("MSH", 9).orElseThrow());
        assertEquals("A01", msg.getComponent("MSH", 9, 2).orElseThrow());
    }

    @Test
    void extractsPatientNameComponents() {
        Hl7V2PipeMessageParser.Hl7Message msg = Hl7V2PipeMessageParser.parse(SAMPLE);
        assertEquals("P12345", msg.getField("PID", 3).orElseThrow());
        assertEquals("KIM", msg.getComponent("PID", 5, 1).orElseThrow());
        assertEquals("MINJI", msg.getComponent("PID", 5, 2).orElseThrow());
    }

    @Test
    void listsRepeatedObxSegments() {
        Hl7V2PipeMessageParser.Hl7Message msg = Hl7V2PipeMessageParser.parse(SAMPLE);
        assertEquals(2, msg.segments("OBX").size());
        assertEquals("120/80", msg.segments("OBX").get(1).field(5).orElseThrow());
    }
}
