package com.msp.starter.bincodec;

import com.msp.bin.bech32.Bech32Codec;
import com.msp.bin.uuxx.UuXxCodec;
import org.junit.jupiter.api.Test;

import java.math.BigInteger;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.HexFormat;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class BinaryCodecKitTest {

    @Test
    void lz4BlockAndFramedRoundTripViaFacade() {
        byte[] payload = "sensor-batch-telemetry-payload-2026,".repeat(30).getBytes(StandardCharsets.UTF_8);

        byte[] rawBlock = BinaryCodecKit.lz4CompressBlock(payload);
        assertTrue(rawBlock.length < payload.length / 4);
        assertArrayEquals(payload, BinaryCodecKit.lz4DecompressBlock(rawBlock, payload.length));

        byte[] framed = BinaryCodecKit.lz4CompressFramed(payload);
        assertArrayEquals(payload, BinaryCodecKit.lz4DecompressFramed(framed));
    }

    @Test
    void deltaZigZagIntAndLongRoundTripViaFacade() {
        int[] metrics = {100, 102, 99, 105, 101, 98, Integer.MAX_VALUE, Integer.MIN_VALUE};
        byte[] packedInts = BinaryCodecKit.encodeDeltaInts(metrics);
        assertArrayEquals(metrics, BinaryCodecKit.decodeDeltaInts(packedInts));

        long[] timestamps = {1_733_670_000_000L, 1_733_670_001_000L, 1_733_670_002_000L, 1_733_670_003_500L};
        byte[] packedLongs = BinaryCodecKit.encodeDeltaLongs(timestamps);
        assertArrayEquals(timestamps, BinaryCodecKit.decodeDeltaLongs(packedLongs));
    }

    @Test
    void cobsZeroByteFreeFramingViaFacade() {
        byte[] binary = new byte[]{0x00, 0x11, 0x00, 0x22, 0x33, 0x00, 0x00, (byte) 0xFF};
        byte[] encoded = BinaryCodecKit.cobsEncode(binary);
        for (byte b : encoded) {
            assertNotEquals(0x00, b);
        }
        assertArrayEquals(binary, BinaryCodecKit.cobsDecode(encoded));

        byte[] frame = BinaryCodecKit.cobsEncodeFrame(binary);
        assertEquals(0x00, frame[frame.length - 1]);
        assertArrayEquals(binary, BinaryCodecKit.cobsDecodeFrame(frame));
    }

    @Test
    void xxHash32And64ReferenceVectorsViaFacade() {
        assertEquals(0x02CC5D05, BinaryCodecKit.xxHash32(new byte[0]));
        assertEquals("02cc5d05", BinaryCodecKit.xxHash32Hex(new byte[0], 0));
        assertEquals(0xEF46DB3751D8E999L, BinaryCodecKit.xxHash64(new byte[0]));
        assertEquals("ef46db3751d8e999", BinaryCodecKit.xxHash64Hex(new byte[0], 0L));
    }

    @Test
    void uuidV7AndV8LifecycleViaFacade() {
        UUID first = BinaryCodecKit.nextUuidV7();
        UUID second = BinaryCodecKit.nextUuidV7();
        assertTrue(second.toString().compareTo(first.toString()) > 0);
        assertEquals(7, first.version());

        long ts = 1_733_670_000_000L;
        UUID fixed = BinaryCodecKit.uuidV7At(ts);
        assertEquals(ts, BinaryCodecKit.extractUuidV7Timestamp(fixed));
        assertEquals(ts, BinaryCodecKit.extractUuidV7Instant(fixed).toEpochMilli());

        UUID custom = BinaryCodecKit.buildUuidV8(0xABCD_1234_5678L, 0x321, 0x1122_3344_5566_7788L);
        assertEquals(8, custom.version());
        assertEquals(custom, BinaryCodecKit.uuidFromBytes(BinaryCodecKit.uuidToBytes(custom)));
    }

    @Test
    void endToEndTelemetryWirePacketPipeline() {
        // 1. Generate time-ordered message ID (UUIDv7)
        UUID packetId = BinaryCodecKit.nextUuidV7();
        byte[] idBytes = BinaryCodecKit.uuidToBytes(packetId);

        // 2. Pack time-series sensor readings with Delta + ZigZag + Varint
        long[] readings = new long[120];
        for (int i = 0; i < readings.length; i++) {
            readings[i] = 50_000L + (i * 10L) + ((i % 4 == 0) ? -3L : 2L);
        }
        byte[] packedReadings = BinaryCodecKit.encodeDeltaLongs(readings);

        // 3. Compress packed telemetry with LZ4 framed codec
        byte[] compressed = BinaryCodecKit.lz4CompressFramed(packedReadings);

        // 4. Assemble wire body [16B UUIDv7 | compressed] and append 8B xxHash64 checksum
        byte[] body = new byte[16 + compressed.length];
        System.arraycopy(idBytes, 0, body, 0, 16);
        System.arraycopy(compressed, 0, body, 16, compressed.length);
        long checksum = BinaryCodecKit.xxHash64(body, 0x2026L);

        ByteBuffer wireBuf = ByteBuffer.allocate(body.length + 8);
        wireBuf.put(body);
        wireBuf.putLong(checksum);

        // 5. Frame with COBS (guaranteed 0x00 only at end of packet)
        byte[] wireFrame = BinaryCodecKit.cobsEncodeFrame(wireBuf.array());
        assertEquals(0x00, wireFrame[wireFrame.length - 1]);
        for (int i = 0; i < wireFrame.length - 1; i++) {
            assertNotEquals(0x00, wireFrame[i]);
        }

        // --- Receiver side ---
        byte[] decodedWire = BinaryCodecKit.cobsDecodeFrame(wireFrame);
        ByteBuffer rxBuf = ByteBuffer.wrap(decodedWire);
        byte[] rxBody = new byte[decodedWire.length - 8];
        rxBuf.get(rxBody);
        long rxChecksum = rxBuf.getLong();

        assertEquals(rxChecksum, BinaryCodecKit.xxHash64(rxBody, 0x2026L));
        UUID rxPacketId = BinaryCodecKit.uuidFromBytes(Arrays.copyOfRange(rxBody, 0, 16));
        assertEquals(packetId, rxPacketId);

        byte[] rxDecompressed = BinaryCodecKit.lz4DecompressFramed(Arrays.copyOfRange(rxBody, 16, rxBody.length));
        long[] rxReadings = BinaryCodecKit.decodeDeltaLongs(rxDecompressed);
        assertArrayEquals(readings, rxReadings);
    }

    // -------------------------------------------------------------------------
    // Batch 2 Integration Tests
    // -------------------------------------------------------------------------

    @Test
    void snappyBlockRoundTripViaFacade() {
        byte[] payload = "snappy-wire-event-log-entry-2026;".repeat(40).getBytes(StandardCharsets.UTF_8);
        byte[] compressed = BinaryCodecKit.snappyCompress(payload);
        assertTrue(compressed.length < payload.length / 4);
        assertEquals(payload.length, BinaryCodecKit.snappyUncompressedLength(compressed));
        assertArrayEquals(payload, BinaryCodecKit.snappyDecompress(compressed));
    }

    @Test
    void canonicalHuffmanRoundTripViaFacade() {
        byte[] text = "aaaabbbccdeeeeeeeeffffggggghhhhhiiiijjjj".repeat(25).getBytes(StandardCharsets.UTF_8);
        byte[] compressed = BinaryCodecKit.huffmanCompress(text);
        assertTrue(compressed.length < text.length / 2);
        assertArrayEquals(text, BinaryCodecKit.huffmanDecompress(compressed));
    }

    @Test
    void packBitsRleRoundTripViaFacade() {
        byte[] scanline = new byte[512];
        Arrays.fill(scanline, 0, 200, (byte) 0xFF);
        Arrays.fill(scanline, 200, 400, (byte) 0x00);
        for (int i = 400; i < 512; i++) {
            scanline[i] = (byte) (i & 0x7F);
        }
        byte[] compressed = BinaryCodecKit.packBitsCompress(scanline);
        assertTrue(compressed.length < 150);
        assertArrayEquals(scanline, BinaryCodecKit.packBitsDecompress(compressed));
    }

    @Test
    void gorillaFloatXorRoundTripViaFacade() {
        double[] metrics = new double[200];
        for (int i = 0; i < metrics.length; i++) {
            metrics[i] = 98.5 + ((i % 4) * 0.125);
        }
        byte[] compressed = BinaryCodecKit.gorillaCompressDoubles(metrics);
        assertTrue(compressed.length < metrics.length * Double.BYTES / 4);
        assertArrayEquals(metrics, BinaryCodecKit.gorillaDecompressDoubles(compressed));
    }

    @Test
    void bitPackingIntArrayRoundTripViaFacade() {
        int[] statusCodes = new int[300];
        for (int i = 0; i < statusCodes.length; i++) {
            statusCodes[i] = i % 32; // fits in 5 bits
        }
        assertEquals(5, BinaryCodecKit.minBitWidth(statusCodes));
        byte[] packed = BinaryCodecKit.bitPackInts(statusCodes);
        assertEquals(5 + 188, packed.length); // 5B header + ceil(300*5/8)=188B
        assertArrayEquals(statusCodes, BinaryCodecKit.bitUnpackInts(packed));

        byte[] fixed8 = BinaryCodecKit.bitPackInts(statusCodes, 8);
        assertArrayEquals(statusCodes, BinaryCodecKit.bitUnpackInts(fixed8));
    }

    @Test
    void endToEndBatch2ColumnarMetricsPipeline() {
        // Combine Gorilla float metrics + BitPacked bucket IDs + Snappy outer block + xxHash64 integrity
        double[] latenciesMs = new double[128];
        int[] bucketIds = new int[128];
        for (int i = 0; i < 128; i++) {
            latenciesMs[i] = 12.25 + ((i % 8) * 0.25);
            bucketIds[i] = i % 16;
        }

        byte[] gorillaBytes = BinaryCodecKit.gorillaCompressDoubles(latenciesMs);
        byte[] packedBuckets = BinaryCodecKit.bitPackInts(bucketIds);

        ByteBuffer combined = ByteBuffer.allocate(8 + gorillaBytes.length + packedBuckets.length);
        combined.putInt(gorillaBytes.length);
        combined.put(gorillaBytes);
        combined.putInt(packedBuckets.length);
        combined.put(packedBuckets);

        byte[] snappyBlock = BinaryCodecKit.snappyCompress(combined.array());
        long digest = BinaryCodecKit.xxHash64(snappyBlock, 0xCAFE_2026L);

        // Verify & decode
        assertEquals(digest, BinaryCodecKit.xxHash64(snappyBlock, 0xCAFE_2026L));
        ByteBuffer rx = ByteBuffer.wrap(BinaryCodecKit.snappyDecompress(snappyBlock));
        byte[] rxGorilla = new byte[rx.getInt()];
        rx.get(rxGorilla);
        byte[] rxBuckets = new byte[rx.getInt()];
        rx.get(rxBuckets);

        assertArrayEquals(latenciesMs, BinaryCodecKit.gorillaDecompressDoubles(rxGorilla));
        assertArrayEquals(bucketIds, BinaryCodecKit.bitUnpackInts(rxBuckets));
    }

    // -------------------------------------------------------------------------
    // Batch 3 Integration Tests (Modules 11..15)
    // -------------------------------------------------------------------------

    @Test
    void eliasGammaDeltaAndGolombRiceViaFacade() {
        int[] docGaps = {1, 2, 3, 5, 8, 13, 21, 34, 55, 89, 1024};
        assertArrayEquals(docGaps, BinaryCodecKit.eliasGammaDecode(BinaryCodecKit.eliasGammaEncode(docGaps)));
        assertArrayEquals(docGaps, BinaryCodecKit.eliasDeltaDecode(BinaryCodecKit.eliasDeltaEncode(docGaps)));

        int[] residuals = {0, 1, 2, 3, 4, 7, 8, 15, 16, 31};
        assertArrayEquals(residuals, BinaryCodecKit.golombRiceDecode(BinaryCodecKit.golombRiceEncode(residuals, 3)));
        assertArrayEquals(residuals, BinaryCodecKit.golombDecode(BinaryCodecKit.golombEncode(residuals, 6)));
    }

    @Test
    void fastBase64UrlAndBase36ViaFacade() {
        byte[] tokenBytes = new byte[]{0x00, 0x00, (byte) 0xFB, (byte) 0xFF, 0x12, 0x34};
        String b64u = BinaryCodecKit.base64UrlEncode(tokenBytes);
        assertFalse(b64u.contains("="));
        assertArrayEquals(tokenBytes, BinaryCodecKit.base64UrlDecode(b64u));

        long id = 0x1122_3344_5566_7788L;
        assertEquals(id, BinaryCodecKit.base64UrlDecodeLong(BinaryCodecKit.base64UrlEncodeLong(id)));
        assertEquals(id, BinaryCodecKit.base36DecodeLong(BinaryCodecKit.base36Encode(id)));

        BigInteger big = new BigInteger("987654321098765432109876543210");
        assertEquals(big, BinaryCodecKit.base36DecodeBigInteger(BinaryCodecKit.base36Encode(big)));

        String b36 = BinaryCodecKit.base36Encode(tokenBytes);
        assertTrue(b36.startsWith("00"));
        assertArrayEquals(tokenBytes, BinaryCodecKit.base36DecodeBytes(b36));
    }

    @Test
    void base85Ascii85Z85AndRfc1924ViaFacade() {
        byte[] raw8 = new byte[]{0, 0, 0, 0, (byte) 0x86, 0x4F, (byte) 0xD2, 0x6F};
        String a85 = BinaryCodecKit.ascii85EncodeFramed(raw8);
        assertTrue(a85.startsWith("<~z"));
        assertArrayEquals(raw8, BinaryCodecKit.ascii85Decode(a85));

        String z85 = BinaryCodecKit.z85Encode(raw8);
        assertEquals(10, z85.length());
        assertArrayEquals(raw8, BinaryCodecKit.z85Decode(z85));

        byte[] hello = "Hello, world!".getBytes(StandardCharsets.US_ASCII);
        String rfc = BinaryCodecKit.rfc1924Encode(hello);
        assertEquals("NM&qnZ!92pZ*pv8Ap", rfc);
        assertArrayEquals(hello, BinaryCodecKit.rfc1924Decode(rfc));
    }

    @Test
    void bech32Bech32mAndSegWitViaFacade() {
        byte[] payload = "wallet-key-01".getBytes(StandardCharsets.UTF_8);
        String addr = BinaryCodecKit.bech32EncodeBytes("msp", payload, Bech32Codec.Encoding.BECH32M);
        assertEquals(Bech32Codec.Encoding.BECH32M, BinaryCodecKit.bech32Decode(addr).encoding());
        assertArrayEquals(payload, BinaryCodecKit.bech32DecodeBytes(addr));

        byte[] taprootProg = HexFormat.of().parseHex(
                "79be667ef9dcbbac55a06295ce870b07029bfcdb2dce28d959f2815b16f81798");
        String taprootAddr = BinaryCodecKit.segWitEncode("bc", 1, taprootProg);
        assertEquals("bc1p0xlxvlhemja6c4dqv22uapctqupfhlxm9h8z3k2e72q4k9hcz7vqzk5jj0", taprootAddr);
        Bech32Codec.SegWitAddress decoded = BinaryCodecKit.segWitDecode(taprootAddr);
        assertEquals(1, decoded.witnessVersion());
        assertEquals(Bech32Codec.Encoding.BECH32M, decoded.encoding());
        assertArrayEquals(taprootProg, decoded.witnessProgram());
    }

    @Test
    void uuEncodeAndXxEncodeViaFacade() {
        byte[] firmware = "MSP-FIRMWARE-CHUNK-2026".repeat(5).getBytes(StandardCharsets.UTF_8);
        String uu = BinaryCodecKit.uuEncode(firmware, "fw.bin", "644");
        UuXxCodec.DecodedFile uuDec = BinaryCodecKit.uuDecode(uu);
        assertEquals("fw.bin", uuDec.filename());
        assertEquals("644", uuDec.mode());
        assertArrayEquals(firmware, uuDec.data());

        String xx = BinaryCodecKit.xxEncode(firmware, "fw.bin", "755");
        UuXxCodec.DecodedFile xxDec = BinaryCodecKit.xxDecode(xx);
        assertEquals("fw.bin", xxDec.filename());
        assertEquals("755", xxDec.mode());
        assertArrayEquals(firmware, xxDec.data());
    }

    @Test
    void batch4BinarySkillsThroughFacade() {
        assertEquals("a=b", BinaryCodecKit.quotedPrintableDecode(BinaryCodecKit.quotedPrintableEncode("a=b")));

        byte[] pb = BinaryCodecKit.protobufEncodeWire(java.util.List.of(
                com.msp.bin.pbwire.ProtobufWireCodec.varint(1, 150)));
        assertEquals(150L, BinaryCodecKit.protobufDecodeWire(pb).get(0).numericValue());

        byte[] avro = BinaryCodecKit.avroEncoder().writeInt(-42).writeString("ok").toByteArray();
        var dec = BinaryCodecKit.avroDecoder(avro);
        assertEquals(-42, dec.readInt());
        assertEquals("ok", dec.readString());

        byte[] bson = BinaryCodecKit.bsonEncode(java.util.Map.of("k", "v"));
        assertEquals("v", BinaryCodecKit.bsonDecode(bson).get("k"));

        byte[] ubj = BinaryCodecKit.ubjsonEncode(java.util.List.of(1, "x", true));
        assertEquals(java.util.List.of(1, "x", true), BinaryCodecKit.ubjsonDecode(ubj));
    }

    @Test
    void batch5BinarySkillsThroughFacade() {
        byte[] smile = BinaryCodecKit.smileEncode(java.util.Map.of("k", "v"));
        assertEquals("v", BinaryCodecKit.smileDecode(smile).get("k"));

        byte[] ns = BinaryCodecKit.netstringEncode("hi".getBytes());
        assertEquals("hi", new String(BinaryCodecKit.netstringDecodeAll(ns).get(0)));

        byte[] slip = BinaryCodecKit.slipEncode(new byte[]{1, (byte) 0xC0, 2});
        assertArrayEquals(new byte[]{1, (byte) 0xC0, 2}, BinaryCodecKit.slipDecode(slip));

        var lfc = BinaryCodecKit.lengthPrefixedCodec(4, 1024);
        assertEquals(1, lfc.decodeAll(lfc.encode("abc".getBytes())).size());

        var bw = BinaryCodecKit.bitWriter();
        bw.writeBits(0b1101, 4);
        assertEquals(0b1101L, BinaryCodecKit.bitReader(bw.toByteArray()).readBits(4));
    }

    @Test
    void batch6BinarySkillsThroughFacade() {
        byte[] packed = BinaryCodecKit.packStruct(">BH", 7, 1024);
        assertEquals(1024, BinaryCodecKit.unpackStruct(">BH", packed).get(1).intValue());
        assertEquals(0x85944171f73967e8L, BinaryCodecKit.fnv1a64("foobar"));
        assertEquals(0x4B37, BinaryCodecKit.crc16Modbus("123456789".getBytes(StandardCharsets.US_ASCII)));
        assertEquals(0x11E60398L, BinaryCodecKit.adler32("Wikipedia".getBytes(StandardCharsets.US_ASCII)));
        assertTrue(BinaryCodecKit.isValidLuhn("79927398713"));
        assertTrue(BinaryCodecKit.isValidDamm("5724"));
    }

    @Test
    void batch7BinarySkillsThroughFacade() {
        var rs = BinaryCodecKit.reedSolomon(2, 1);
        byte[][] shards = rs.encode(new byte[][]{{1, 2}, {3, 4}});
        shards[0] = new byte[2];
        assertArrayEquals(new byte[]{1, 2}, rs.reconstructData(shards, new boolean[]{false, true, true})[0]);

        byte[] ecc = BinaryCodecKit.encodeHammingSecded("OK".getBytes(StandardCharsets.US_ASCII));
        ecc[0] ^= 0x02;
        assertArrayEquals("OK".getBytes(StandardCharsets.US_ASCII), BinaryCodecKit.decodeHammingSecded(ecc));

        assertEquals(21, BinaryCodecKit.generateQrCode("MSP").size());
        assertEquals(95, BinaryCodecKit.encodeEan13Barcode("4006381333931").length());
        assertTrue(BinaryCodecKit.encodeCode128B("A1").length() > 30);

        java.io.ByteArrayOutputStream png = new java.io.ByteArrayOutputStream();
        png.writeBytes(com.msp.bin.pngmeta.PngChunkMetadataReader.PNG_SIGNATURE);
        com.msp.bin.pngmeta.PngChunkMetadataReader.writeChunk(png, "IHDR",
                java.nio.ByteBuffer.allocate(13).putInt(10).putInt(20).put((byte) 8).put((byte) 2).put((byte) 0).put((byte) 0).put((byte) 0).array());
        com.msp.bin.pngmeta.PngChunkMetadataReader.writeChunk(png, "IEND", new byte[0]);
        assertEquals(10, BinaryCodecKit.readPngIhdr(png.toByteArray()).width());
    }

    @Test
    void batch8BinarySkillsThroughFacade() {
        byte[] jpg = new byte[]{(byte) 0xFF, (byte) 0xD8, (byte) 0xFF, (byte) 0xC0, 0x00, 0x0B, 8, 0x00, 0x10, 0x00, 0x20, 3, 0, 0, 0};
        assertEquals(32, BinaryCodecKit.readJpegHeader(jpg).width());

        byte[] gif = new byte[]{'G', 'I', 'F', '8', '9', 'a', 0x10, 0x00, 0x08, 0x00};
        assertEquals(16, BinaryCodecKit.probeImageHeader(gif).width());

        byte[] wav = com.msp.bin.wavriff.WavRiffHeaderCodec.encodePcmHeader(1, 16_000, 16, 32_000);
        assertEquals(1.0, BinaryCodecKit.parseWavHeader(wav).durationSeconds(), 1e-9);

        byte[] id3 = com.msp.bin.mp3id3.Mp3Id3TagReader.buildId3v23(java.util.Map.of("TIT2", "Track1"));
        assertEquals("Track1", BinaryCodecKit.readMp3Id3(id3).title());

        var pdf = BinaryCodecKit.inspectPdfSummary("%PDF-1.7\n<< /Type /Pages /Count 2 >>\n%%EOF".getBytes(StandardCharsets.ISO_8859_1));
        assertEquals(2, pdf.pageCount());
    }

    @Test
    void batch9BinarySkillsThroughFacade() throws Exception {
        byte[] clsBytes;
        try (var is = BinaryCodecKit.class.getResourceAsStream("/" + BinaryCodecKit.class.getName().replace('.', '/') + ".class")) {
            clsBytes = is.readAllBytes();
        }
        assertEquals(21, BinaryCodecKit.readJavaClassfileHeader(clsBytes).javaRelease());

        var zipOut = new java.io.ByteArrayOutputStream();
        try (var zos = new java.util.zip.ZipOutputStream(zipOut)) {
            zos.putNextEntry(new java.util.zip.ZipEntry("a.txt"));
            zos.write("hi".getBytes(StandardCharsets.UTF_8));
            zos.closeEntry();
        }
        assertEquals(1, BinaryCodecKit.inspectZipCentralDir(zipOut.toByteArray()).size());

        var gzOut = new java.io.ByteArrayOutputStream();
        try (var gos = new java.util.zip.GZIPOutputStream(gzOut)) {
            gos.write("abc".getBytes(StandardCharsets.UTF_8));
        }
        assertEquals(3L, BinaryCodecKit.readGzipMemberHeader(gzOut.toByteArray()).isize());

        assertEquals(27, BinaryCodecKit.generateKsuid(java.time.Instant.parse("2026-12-01T00:00:00Z"), new java.util.Random(1)).length());

        var sqids = BinaryCodecKit.defaultSqidsObfuscator();
        assertEquals(java.util.List.of(42L), sqids.decode(sqids.encode(42L)));
    }

    @Test
    void batch10BinarySkillsThroughFacade() {
        assertEquals(com.msp.bin.execmagic.ExecutableMagicInspector.Format.WASM,
                BinaryCodecKit.inspectExecutableMagic(new byte[]{0x00, 'a', 's', 'm'}).format());
        UUID id = UUID.fromString("550e8400-e29b-41d4-a716-446655440000");
        assertEquals(id, com.msp.bin.shortuuid.ShortUuidBase58Codec.decode(BinaryCodecKit.encodeShortUuidBase58(id)));
        assertEquals((short) 0x3C00, BinaryCodecKit.floatToHalf16(1.0f));
        assertArrayEquals(new byte[]{0x12, 0x34, 0x5C}, BinaryCodecKit.encodePackedBcd("12345", false));
        assertEquals("HELLO", com.msp.bin.ebcdic.EbcdicCp037AsciiCodec.ebcdicToAscii(BinaryCodecKit.asciiToEbcdicCp037("HELLO")));
    }
}
