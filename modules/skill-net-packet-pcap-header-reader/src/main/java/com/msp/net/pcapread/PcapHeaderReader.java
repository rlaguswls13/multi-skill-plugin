package com.msp.net.pcapread;

import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/**
 * Pure Java 21 binary libpcap global header and per-packet record header reader.
 */
public final class PcapHeaderReader {

    public static final int MAGIC_LE_MICRO = 0xA1B2C3D4;
    public static final int MAGIC_LE_NANO = 0xA1B23C4D;

    public record GlobalHeader(
            ByteOrder byteOrder,
            boolean nanosecondResolution,
            int versionMajor,
            int versionMinor,
            long snapLen,
            long linkType) {
    }

    public record PacketHeader(long tsSec, long tsSubsec, int capturedLength, int originalLength) {
    }

    public record PcapFile(GlobalHeader globalHeader, List<PacketHeader> packetHeaders) {
    }

    private PcapHeaderReader() {
    }

    public static GlobalHeader readGlobalHeader(byte[] bytes) {
        Objects.requireNonNull(bytes, "bytes must not be null");
        if (bytes.length < 24) {
            throw new IllegalArgumentException("PCAP global header requires at least 24 bytes");
        }
        ByteBuffer probe = ByteBuffer.wrap(bytes, 0, 24).order(ByteOrder.LITTLE_ENDIAN);
        int magicLe = probe.getInt(0);
        ByteOrder order;
        boolean nano;
        if (magicLe == MAGIC_LE_MICRO) {
            order = ByteOrder.LITTLE_ENDIAN;
            nano = false;
        } else if (magicLe == MAGIC_LE_NANO) {
            order = ByteOrder.LITTLE_ENDIAN;
            nano = true;
        } else {
            int magicBe = ByteBuffer.wrap(bytes, 0, 4).order(ByteOrder.BIG_ENDIAN).getInt(0);
            if (magicBe == MAGIC_LE_MICRO) {
                order = ByteOrder.BIG_ENDIAN;
                nano = false;
            } else if (magicBe == MAGIC_LE_NANO) {
                order = ByteOrder.BIG_ENDIAN;
                nano = true;
            } else {
                throw new IllegalArgumentException(String.format("Unknown PCAP magic: 0x%08X", magicBe));
            }
        }
        ByteBuffer bb = ByteBuffer.wrap(bytes, 0, 24).order(order);
        int maj = Short.toUnsignedInt(bb.getShort(4));
        int min = Short.toUnsignedInt(bb.getShort(6));
        long snapLen = Integer.toUnsignedLong(bb.getInt(16));
        long linkType = Integer.toUnsignedLong(bb.getInt(20));
        return new GlobalHeader(order, nano, maj, min, snapLen, linkType);
    }

    public static PcapFile scanPacketHeaders(byte[] pcapBytes) {
        GlobalHeader gh = readGlobalHeader(pcapBytes);
        ByteBuffer bb = ByteBuffer.wrap(pcapBytes).order(gh.byteOrder());
        int offset = 24;
        List<PacketHeader> packets = new ArrayList<>();
        while (offset + 16 <= pcapBytes.length) {
            long tsSec = Integer.toUnsignedLong(bb.getInt(offset));
            long tsSub = Integer.toUnsignedLong(bb.getInt(offset + 4));
            int capLen = bb.getInt(offset + 8);
            int origLen = bb.getInt(offset + 12);
            offset += 16;
            if (capLen < 0 || offset + capLen > pcapBytes.length) {
                break;
            }
            packets.add(new PacketHeader(tsSec, tsSub, capLen, origLen));
            offset += capLen;
        }
        return new PcapFile(gh, List.copyOf(packets));
    }
}
