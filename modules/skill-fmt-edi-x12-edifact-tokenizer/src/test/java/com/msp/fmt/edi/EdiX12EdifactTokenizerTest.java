package com.msp.fmt.edi;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class EdiX12EdifactTokenizerTest {

    @Test
    void tokenizesX12SegmentsAndElements() {
        String x12 = "ISA*00*          *00~GS*PO*SENDER*RECEIVER~ST*850*0001~";
        var segs = EdiX12EdifactTokenizer.tokenize(x12, EdiX12EdifactTokenizer.Standard.X12);
        assertEquals(3, segs.size());
        assertEquals("GS", segs.get(1).tag());
        assertEquals(List.of("PO", "SENDER", "RECEIVER"), segs.get(1).elements());
    }

    @Test
    void tokenizesEdifactWithReleaseCharacterEscaping() {
        String edifact = "UNH+1+ORDERS:D:96A:UN'FTX+AAI+++Price?+Tax?'OK'";
        var segs = EdiX12EdifactTokenizer.tokenize(edifact, EdiX12EdifactTokenizer.Standard.EDIFACT);
        assertEquals(2, segs.size());
        assertEquals("FTX", segs.get(1).tag());
        assertEquals("Price+Tax'OK", segs.get(1).elements().get(3));
    }

    @Test
    void returnsEmptyOnBlankInput() {
        assertTrue(EdiX12EdifactTokenizer.tokenize("   ", EdiX12EdifactTokenizer.Standard.X12).isEmpty());
    }
}
