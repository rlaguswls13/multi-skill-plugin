package com.msp.net.pcapread;

import org.junit.jupiter.api.Test;

import java.nio.ByteBuffer;
import java.nio.ByteOrder;

import static org.junit.jupiter.api.Assertions.*;

class PcapHeaderReaderTest {

    @Test
    void readsLittleEndianGlobalHeaderAndPacketHeaders() {
        ByteBuffer bb = ByteBuffer.allocate(24 + 16 + 4).order(ByteOrder.LITTLE_ENDIAN);
        bb.putInt(PcapHeaderReader.MAGIC_LE_MICRO);
        bb.putShort((short) 2).putShort((short) 4);
        bb.putInt(0).putInt(0).putInt(65535).putInt(1); // Ethernet
        bb.putInt(1700000000).putInt(500).putInt(4).putInt(60);
        bb.putInt(0x01020304);

        var file = PcapHeaderReader.scanPacketHeaders(bb.array());
        assertEquals(ByteOrder.LITTLE_ENDIAN, file.globalHeader().byteOrder());
        assertEquals(2, file.globalHeader().versionMajor());
        assertEquals(1, file.globalHeader().linkType());
        assertEquals(1, file.packetHeaders().size());
        assertEquals(60, file.packetHeaders().get(0).originalLength());
    }

    @Test
    void detectsBigEndianNanosecondPcap() {
        ByteBuffer bb = ByteBuffer.allocate(24).order(ByteOrder.BIG_ENDIAN);
        bb.putInt(PcapHeaderReader.MAGIC_LE_NANO);
        bb.putShort((short) 2).putShort((short) 4);
        bb.putInt(0).putInt(0).putInt(262144).putInt(101);

        var gh = PcapHeaderReader.readGlobalHeader(bb.array());
        assertEquals(ByteOrder.BIG_ENDIAN, gh.byteOrder());
        assertTrue(gh.nanosecondResolution());
        assertEquals(101, gh.linkType());
    }

    @Test
    void rejectsInvalidMagicOrTruncatedHeader() {
        assertThrows(IllegalArgumentException.class, () -> PcapHeaderReader.readGlobalHeader(new byte[10]));
        assertThrows(IllegalArgumentException.class, () -> PcapHeaderReader.readGlobalHeader(new byte[24]));
    }
}
