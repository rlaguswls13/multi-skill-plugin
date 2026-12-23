package com.msp.text.drain;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class LogDrainTemplateMinerTest {

    @Test
    void mergesSimilarLogsIntoWildcardTemplate() {
        var miner = new LogDrainTemplateMiner(0.5);
        miner.ingest("User alice logged in from 10.0.0.1");
        var c2 = miner.ingest("User bob logged in from 10.0.0.2");
        assertEquals(2, c2.count());
        assertEquals("User <*> logged in from <*>", c2.templateString());
        assertEquals(1, miner.clusters().size());
    }

    @Test
    void separatesDifferentLogStructures() {
        var miner = new LogDrainTemplateMiner(0.6);
        miner.ingest("GET /orders 200");
        miner.ingest("Database connection failed due to timeout");
        assertEquals(2, miner.clusters().size());
    }

    @Test
    void rejectsInvalidThreshold() {
        assertThrows(IllegalArgumentException.class, () -> new LogDrainTemplateMiner(0.0));
    }
}
