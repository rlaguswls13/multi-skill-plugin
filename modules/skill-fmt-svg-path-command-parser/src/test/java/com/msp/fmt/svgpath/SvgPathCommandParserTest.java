package com.msp.fmt.svgpath;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class SvgPathCommandParserTest {

    @Test
    void parsesAbsoluteAndCloseCommands() {
        List<SvgPathCommandParser.PathCommand> cmds = SvgPathCommandParser.parse("M 10 20 L 30 40 H 50 V 60 Z");
        assertEquals(5, cmds.size());
        assertEquals('M', cmds.get(0).command());
        assertEquals('Z', cmds.get(4).command());
    }

    @Test
    void computesBoundingBoxForRectanglePath() {
        SvgPathCommandParser.BoundingBox box = SvgPathCommandParser.computeBoundingBox("M 10 20 h 100 v 50 h -100 z");
        assertEquals(10.0, box.minX(), 1e-6);
        assertEquals(20.0, box.minY(), 1e-6);
        assertEquals(100.0, box.width(), 1e-6);
        assertEquals(50.0, box.height(), 1e-6);
    }

    @Test
    void supportsImplicitLineToAfterMoveTo() {
        List<SvgPathCommandParser.PathCommand> cmds = SvgPathCommandParser.parse("M 0 0 10 10 20 5");
        assertEquals(3, cmds.size());
        assertEquals('M', cmds.get(0).command());
        assertEquals('L', cmds.get(1).command());
        assertEquals('L', cmds.get(2).command());
    }
}
