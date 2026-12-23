package com.msp.obs.corrid;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class CorrelationIdGeneratorTest {

    @Test
    void generatesValidPrefixedUniqueIds() {
        var gen = new CorrelationIdGenerator("req");
        String id1 = gen.generate();
        String id2 = gen.generate();
        assertTrue(id1.startsWith("req-"));
        assertTrue(CorrelationIdGenerator.isValid(id1));
        assertNotEquals(id1, id2);
    }

    @Test
    void reusesValidIncomingIdAndReplacesInvalid() {
        var gen = new CorrelationIdGenerator("cid");
        assertEquals("trace-12345678", gen.getOrGenerate("trace-12345678"));
        assertTrue(gen.getOrGenerate("bad id with spaces!").startsWith("cid-"));
    }

    @Test
    void rejectsInvalidPrefix() {
        assertThrows(IllegalArgumentException.class, () -> new CorrelationIdGenerator("bad prefix!"));
    }
}
