package com.msp.bin.crc16;

import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;

import static org.junit.jupiter.api.Assertions.*;

class Crc8Crc16ChecksumTest {

    private static final byte[] CHECK_BYTES = "123456789".getBytes(StandardCharsets.US_ASCII);

    @Test
    void matchesStandardCheckVectors() {
        assertEquals(0xF4, Crc8Crc16Checksum.crc8Smbus(CHECK_BYTES));
        assertEquals(0x4B37, Crc8Crc16Checksum.crc16Modbus(CHECK_BYTES));
        assertEquals(0x29B1, Crc8Crc16Checksum.crc16CcittFalse(CHECK_BYTES));
    }

    @Test
    void handlesEmptyByteArray() {
        assertEquals(0x00, Crc8Crc16Checksum.crc8Smbus(new byte[0]));
        assertEquals(0xFFFF, Crc8Crc16Checksum.crc16Modbus(new byte[0]));
        assertEquals(0xFFFF, Crc8Crc16Checksum.crc16CcittFalse(new byte[0]));
    }

    @Test
    void rejectsNullData() {
        assertThrows(NullPointerException.class, () -> Crc8Crc16Checksum.crc16Modbus(null));
    }
}
