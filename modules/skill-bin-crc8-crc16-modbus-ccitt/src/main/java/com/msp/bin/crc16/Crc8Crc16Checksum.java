package com.msp.bin.crc16;

import java.util.Objects;

/**
 * Pure Java CRC-8 (SMBus poly 0x07), CRC-16/MODBUS (reflected 0xA001, init 0xFFFF),
 * and CRC-16/CCITT-FALSE (poly 0x1021, init 0xFFFF) checksum calculators.
 */
public final class Crc8Crc16Checksum {

    private Crc8Crc16Checksum() {
    }

    /** CRC-8/SMBUS: poly=0x07, init=0x00, check("123456789") = 0xF4. */
    public static int crc8Smbus(byte[] data) {
        Objects.requireNonNull(data, "data");
        int crc = 0x00;
        for (byte b : data) {
            crc ^= (b & 0xFF);
            for (int bit = 0; bit < 8; bit++) {
                if ((crc & 0x80) != 0) {
                    crc = ((crc << 1) ^ 0x07) & 0xFF;
                } else {
                    crc = (crc << 1) & 0xFF;
                }
            }
        }
        return crc;
    }

    /** CRC-16/MODBUS: poly=0x8005 reflected (0xA001), init=0xFFFF, check("123456789") = 0x4B37. */
    public static int crc16Modbus(byte[] data) {
        Objects.requireNonNull(data, "data");
        int crc = 0xFFFF;
        for (byte b : data) {
            crc ^= (b & 0xFF);
            for (int bit = 0; bit < 8; bit++) {
                if ((crc & 0x0001) != 0) {
                    crc = (crc >>> 1) ^ 0xA001;
                } else {
                    crc >>>= 1;
                }
            }
        }
        return crc & 0xFFFF;
    }

    /** CRC-16/CCITT-FALSE: poly=0x1021, init=0xFFFF, check("123456789") = 0x29B1. */
    public static int crc16CcittFalse(byte[] data) {
        Objects.requireNonNull(data, "data");
        int crc = 0xFFFF;
        for (byte b : data) {
            crc ^= (b & 0xFF) << 8;
            for (int bit = 0; bit < 8; bit++) {
                if ((crc & 0x8000) != 0) {
                    crc = ((crc << 1) ^ 0x1021) & 0xFFFF;
                } else {
                    crc = (crc << 1) & 0xFFFF;
                }
            }
        }
        return crc;
    }
}
