package com.msp.starter.bincodec;

import com.msp.bin.bitpack.BitPackingCodec;
import com.msp.bin.cobs.CobsCodec;
import com.msp.bin.deltazigzag.DeltaZigZagCodec;
import com.msp.bin.gorilla.GorillaFloatXorCodec;
import com.msp.bin.huffman.CanonicalHuffmanCodec;
import com.msp.bin.lz4.Lz4BlockCodec;
import com.msp.bin.packbits.PackBitsCodec;
import com.msp.bin.snappy.SnappyBlockCodec;
import com.msp.bin.uuidv7.UuidV7V8Codec;
import com.msp.bin.xxhash.XxHash;

import java.time.Instant;
import java.util.UUID;

/**
 * Unified zero-dependency Java 21 Facade for {@code starter-binary-codec} (Group G08),
 * aggregating LZ4 block compression, Delta+ZigZag+Varint time-series packing,
 * COBS byte stuffing, xxHash32/xxHash64, and RFC 9562 UUIDv7/UUIDv8 codecs.
 */
public final class BinaryCodecKit {

    private BinaryCodecKit() {
    }

    // -------------------------------------------------------------------------
    // 1. LZ4 Block Compression & Framing
    // -------------------------------------------------------------------------

    public static byte[] lz4CompressBlock(byte[] src) {
        return Lz4BlockCodec.compressBlock(src);
    }

    public static byte[] lz4DecompressBlock(byte[] compressed, int expectedUncompressedLength) {
        return Lz4BlockCodec.decompressBlock(compressed, expectedUncompressedLength);
    }

    public static byte[] lz4CompressFramed(byte[] src) {
        return Lz4BlockCodec.compressWithLengthPrefix(src);
    }

    public static byte[] lz4DecompressFramed(byte[] framed) {
        return Lz4BlockCodec.decompressWithLengthPrefix(framed);
    }

    // -------------------------------------------------------------------------
    // 2. Time-Series Delta + ZigZag + Varint Codec
    // -------------------------------------------------------------------------

    public static byte[] encodeDeltaInts(int[] values) {
        return DeltaZigZagCodec.encodeInts(values);
    }

    public static int[] decodeDeltaInts(byte[] encoded) {
        return DeltaZigZagCodec.decodeInts(encoded);
    }

    public static byte[] encodeDeltaLongs(long[] values) {
        return DeltaZigZagCodec.encodeLongs(values);
    }

    public static long[] decodeDeltaLongs(byte[] encoded) {
        return DeltaZigZagCodec.decodeLongs(encoded);
    }

    // -------------------------------------------------------------------------
    // 3. COBS Byte Stuffing (Zero-0x00 Wire Framing)
    // -------------------------------------------------------------------------

    public static byte[] cobsEncode(byte[] data) {
        return CobsCodec.encode(data);
    }

    public static byte[] cobsDecode(byte[] encoded) {
        return CobsCodec.decode(encoded);
    }

    public static byte[] cobsEncodeFrame(byte[] data) {
        return CobsCodec.encodeFrame(data);
    }

    public static byte[] cobsDecodeFrame(byte[] frame) {
        return CobsCodec.decodeFrame(frame);
    }

    // -------------------------------------------------------------------------
    // 4. xxHash32 & xxHash64 Fast Hashing
    // -------------------------------------------------------------------------

    public static int xxHash32(byte[] data) {
        return XxHash.hash32(data);
    }

    public static int xxHash32(byte[] data, int seed) {
        return XxHash.hash32(data, seed);
    }

    public static String xxHash32Hex(byte[] data, int seed) {
        return XxHash.hash32Hex(data, seed);
    }

    public static long xxHash64(byte[] data) {
        return XxHash.hash64(data);
    }

    public static long xxHash64(byte[] data, long seed) {
        return XxHash.hash64(data, seed);
    }

    public static String xxHash64Hex(byte[] data, long seed) {
        return XxHash.hash64Hex(data, seed);
    }

    // -------------------------------------------------------------------------
    // 5. RFC 9562 UUIDv7 & UUIDv8 Codec
    // -------------------------------------------------------------------------

    public static UUID nextUuidV7() {
        return UuidV7V8Codec.generateV7();
    }

    public static UUID uuidV7At(long epochMillis) {
        return UuidV7V8Codec.generateV7(epochMillis);
    }

    public static long extractUuidV7Timestamp(UUID uuid) {
        return UuidV7V8Codec.extractTimestampMillis(uuid);
    }

    public static Instant extractUuidV7Instant(UUID uuid) {
        return UuidV7V8Codec.extractInstant(uuid);
    }

    public static UUID buildUuidV8(long customA48, int customB12, long customC62) {
        return UuidV7V8Codec.buildV8(customA48, customB12, customC62);
    }

    public static byte[] uuidToBytes(UUID uuid) {
        return UuidV7V8Codec.toBytes(uuid);
    }

    public static UUID uuidFromBytes(byte[] bytes) {
        return UuidV7V8Codec.fromBytes(bytes);
    }

    // -------------------------------------------------------------------------
    // 6. Snappy Block Compression (Batch 2)
    // -------------------------------------------------------------------------

    public static byte[] snappyCompress(byte[] src) {
        return SnappyBlockCodec.compress(src);
    }

    public static byte[] snappyDecompress(byte[] compressed) {
        return SnappyBlockCodec.decompress(compressed);
    }

    public static int snappyUncompressedLength(byte[] compressed) {
        return SnappyBlockCodec.uncompressedLength(compressed);
    }

    // -------------------------------------------------------------------------
    // 7. Canonical Huffman Compression (Batch 2)
    // -------------------------------------------------------------------------

    public static byte[] huffmanCompress(byte[] data) {
        return CanonicalHuffmanCodec.compress(data);
    }

    public static byte[] huffmanDecompress(byte[] compressed) {
        return CanonicalHuffmanCodec.decompress(compressed);
    }

    // -------------------------------------------------------------------------
    // 8. Apple/TIFF PackBits RLE Compression (Batch 2)
    // -------------------------------------------------------------------------

    public static byte[] packBitsCompress(byte[] src) {
        return PackBitsCodec.compress(src);
    }

    public static byte[] packBitsDecompress(byte[] encoded) {
        return PackBitsCodec.decompress(encoded);
    }

    // -------------------------------------------------------------------------
    // 9. Facebook Gorilla Time-Series double[] XOR Compression (Batch 2)
    // -------------------------------------------------------------------------

    public static byte[] gorillaCompressDoubles(double[] values) {
        return GorillaFloatXorCodec.compress(values);
    }

    public static double[] gorillaDecompressDoubles(byte[] compressed) {
        return GorillaFloatXorCodec.decompress(compressed);
    }

    // -------------------------------------------------------------------------
    // 10. Fixed Bit-Width (1..31 bits) Non-Negative int[] BitPacking (Batch 2)
    // -------------------------------------------------------------------------

    public static int minBitWidth(int[] values) {
        return BitPackingCodec.minBitWidth(values);
    }

    public static byte[] bitPackInts(int[] values) {
        return BitPackingCodec.pack(values);
    }

    public static byte[] bitPackInts(int[] values, int bitWidth) {
        return BitPackingCodec.pack(values, bitWidth);
    }

    public static int[] bitUnpackInts(byte[] packed) {
        return BitPackingCodec.unpack(packed);
    }
}
