package com.msp.starter.bincodec;

import com.msp.bin.base85.Base85Codec;
import com.msp.bin.basefast.Base36Base64UrlCodec;
import com.msp.bin.bech32.Bech32Codec;
import com.msp.bin.bitpack.BitPackingCodec;
import com.msp.bin.cobs.CobsCodec;
import com.msp.bin.deltazigzag.DeltaZigZagCodec;
import com.msp.bin.elias.EliasGolombCodec;
import com.msp.bin.gorilla.GorillaFloatXorCodec;
import com.msp.bin.huffman.CanonicalHuffmanCodec;
import com.msp.bin.lz4.Lz4BlockCodec;
import com.msp.bin.packbits.PackBitsCodec;
import com.msp.bin.snappy.SnappyBlockCodec;
import com.msp.bin.uuidv7.UuidV7V8Codec;
import com.msp.bin.uuxx.UuXxCodec;
import com.msp.bin.xxhash.XxHash;

import java.math.BigInteger;
import java.time.Instant;
import java.util.UUID;

/**
 * Unified zero-dependency Java 21 Facade for {@code starter-binary-codec} (Group G08 — 15 Modules),
 * aggregating LZ4, Delta+ZigZag+Varint, COBS, xxHash32/64, RFC 9562 UUIDv7/v8, Snappy,
 * Canonical Huffman, PackBits RLE, Gorilla Float XOR, Fixed Bit-Width BitPacking,
 * Elias Gamma/Delta/Golomb-Rice, Fast Base36/Base64URL, Ascii85/Z85/RFC1924 Base85,
 * BIP-173/350 Bech32/Bech32m, and Legacy UUEncode/XXEncode codecs.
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

    // -------------------------------------------------------------------------
    // 11. Elias Gamma / Elias Delta / Golomb-Rice Variable-Length Codec (Batch 3)
    // -------------------------------------------------------------------------

    public static byte[] eliasGammaEncode(int[] values) {
        return EliasGolombCodec.encodeGamma(values);
    }

    public static int[] eliasGammaDecode(byte[] encoded) {
        return EliasGolombCodec.decodeGamma(encoded);
    }

    public static byte[] eliasDeltaEncode(int[] values) {
        return EliasGolombCodec.encodeDelta(values);
    }

    public static int[] eliasDeltaDecode(byte[] encoded) {
        return EliasGolombCodec.decodeDelta(encoded);
    }

    public static byte[] golombRiceEncode(int[] values, int k) {
        return EliasGolombCodec.encodeRice(values, k);
    }

    public static int[] golombRiceDecode(byte[] encoded) {
        return EliasGolombCodec.decodeRice(encoded);
    }

    public static byte[] golombEncode(int[] values, int m) {
        return EliasGolombCodec.encodeGolomb(values, m);
    }

    public static int[] golombDecode(byte[] encoded) {
        return EliasGolombCodec.decodeGolomb(encoded);
    }

    // -------------------------------------------------------------------------
    // 12. Zero-Padding Base64URL & Leading-Zero-Preserving Base36 (Batch 3)
    // -------------------------------------------------------------------------

    public static String base64UrlEncode(byte[] data) {
        return Base36Base64UrlCodec.encodeBase64Url(data);
    }

    public static byte[] base64UrlDecode(String encoded) {
        return Base36Base64UrlCodec.decodeBase64Url(encoded);
    }

    public static String base64UrlEncodeLong(long value) {
        return Base36Base64UrlCodec.encodeBase64UrlLong(value);
    }

    public static long base64UrlDecodeLong(String encoded) {
        return Base36Base64UrlCodec.decodeBase64UrlLong(encoded);
    }

    public static String base36Encode(long value) {
        return Base36Base64UrlCodec.encodeBase36(value);
    }

    public static long base36DecodeLong(String encoded) {
        return Base36Base64UrlCodec.decodeBase36Long(encoded);
    }

    public static String base36Encode(BigInteger value) {
        return Base36Base64UrlCodec.encodeBase36(value);
    }

    public static BigInteger base36DecodeBigInteger(String encoded) {
        return Base36Base64UrlCodec.decodeBase36BigInteger(encoded);
    }

    public static String base36Encode(byte[] data) {
        return Base36Base64UrlCodec.encodeBase36(data);
    }

    public static byte[] base36DecodeBytes(String encoded) {
        return Base36Base64UrlCodec.decodeBase36Bytes(encoded);
    }

    // -------------------------------------------------------------------------
    // 13. Ascii85 / ZeroMQ Z85 / RFC 1924 Base85 Codec (Batch 3)
    // -------------------------------------------------------------------------

    public static String ascii85Encode(byte[] data) {
        return Base85Codec.encodeAscii85(data);
    }

    public static String ascii85EncodeFramed(byte[] data) {
        return Base85Codec.encodeAscii85Framed(data);
    }

    public static byte[] ascii85Decode(String encoded) {
        return Base85Codec.decodeAscii85(encoded);
    }

    public static String z85Encode(byte[] data) {
        return Base85Codec.encodeZ85(data);
    }

    public static byte[] z85Decode(String encoded) {
        return Base85Codec.decodeZ85(encoded);
    }

    public static String rfc1924Encode(byte[] data) {
        return Base85Codec.encodeRfc1924(data);
    }

    public static byte[] rfc1924Decode(String encoded) {
        return Base85Codec.decodeRfc1924(encoded);
    }

    // -------------------------------------------------------------------------
    // 14. BIP-173 Bech32 & BIP-350 Bech32m Address Codec (Batch 3)
    // -------------------------------------------------------------------------

    public static String bech32EncodeBytes(String hrp, byte[] rawBytes, Bech32Codec.Encoding encoding) {
        return Bech32Codec.encodeBytes(hrp, rawBytes, encoding);
    }

    public static byte[] bech32DecodeBytes(String bech32) {
        return Bech32Codec.decodeBytes(bech32);
    }

    public static Bech32Codec.Decoded bech32Decode(String bech32) {
        return Bech32Codec.decode(bech32);
    }

    public static String segWitEncode(String hrp, int witnessVersion, byte[] witnessProgram) {
        return Bech32Codec.encodeSegWit(hrp, witnessVersion, witnessProgram);
    }

    public static Bech32Codec.SegWitAddress segWitDecode(String address) {
        return Bech32Codec.decodeSegWit(address);
    }

    // -------------------------------------------------------------------------
    // 15. Legacy UUEncode & XXEncode Codec (Batch 3)
    // -------------------------------------------------------------------------

    public static String uuEncode(byte[] data, String filename) {
        return UuXxCodec.encodeUu(data, filename);
    }

    public static String uuEncode(byte[] data, String filename, String mode) {
        return UuXxCodec.encodeUu(data, filename, mode);
    }

    public static UuXxCodec.DecodedFile uuDecode(String encoded) {
        return UuXxCodec.decodeUu(encoded);
    }

    public static String xxEncode(byte[] data, String filename) {
        return UuXxCodec.encodeXx(data, filename);
    }

    public static String xxEncode(byte[] data, String filename, String mode) {
        return UuXxCodec.encodeXx(data, filename, mode);
    }

    public static UuXxCodec.DecodedFile xxDecode(String encoded) {
        return UuXxCodec.decodeXx(encoded);
    }

    // -------------------------------------------------------------------------
    // 16. RFC 2045 Quoted-Printable Codec (Batch 4)
    // -------------------------------------------------------------------------

    public static String quotedPrintableEncode(String utf8) {
        return com.msp.bin.qp.QuotedPrintableCodec.encodeUtf8(utf8);
    }

    public static String quotedPrintableDecode(String encoded) {
        return com.msp.bin.qp.QuotedPrintableCodec.decodeUtf8(encoded);
    }

    // -------------------------------------------------------------------------
    // 17. Schema-less Protobuf Wire Codec (Batch 4)
    // -------------------------------------------------------------------------

    public static byte[] protobufEncodeWire(java.util.List<com.msp.bin.pbwire.ProtobufWireCodec.WireField> fields) {
        return com.msp.bin.pbwire.ProtobufWireCodec.encode(fields);
    }

    public static java.util.List<com.msp.bin.pbwire.ProtobufWireCodec.WireField> protobufDecodeWire(byte[] raw) {
        return com.msp.bin.pbwire.ProtobufWireCodec.decode(raw);
    }

    // -------------------------------------------------------------------------
    // 18. Avro ZigZag Binary Codec (Batch 4)
    // -------------------------------------------------------------------------

    public static com.msp.bin.avro.AvroBinaryCodec.Encoder avroEncoder() {
        return com.msp.bin.avro.AvroBinaryCodec.encoder();
    }

    public static com.msp.bin.avro.AvroBinaryCodec.Decoder avroDecoder(byte[] data) {
        return com.msp.bin.avro.AvroBinaryCodec.decoder(data);
    }

    // -------------------------------------------------------------------------
    // 19. BSON 1.1 Document Codec (Batch 4)
    // -------------------------------------------------------------------------

    public static byte[] bsonEncode(java.util.Map<String, ?> document) {
        return com.msp.bin.bson.BsonDocumentCodec.encode(document);
    }

    public static java.util.Map<String, Object> bsonDecode(byte[] bson) {
        return com.msp.bin.bson.BsonDocumentCodec.decode(bson);
    }

    // -------------------------------------------------------------------------
    // 20. UBJSON Binary Codec (Batch 4)
    // -------------------------------------------------------------------------

    public static byte[] ubjsonEncode(Object value) {
        return com.msp.bin.ubjson.UbjsonCodec.encode(value);
    }

    public static Object ubjsonDecode(byte[] raw) {
        return com.msp.bin.ubjson.UbjsonCodec.decode(raw);
    }

    // -------------------------------------------------------------------------
    // 21. Smile Binary JSON Lite (Batch 5)
    // -------------------------------------------------------------------------

    public static byte[] smileEncode(java.util.Map<String, Object> map) {
        return com.msp.bin.smile.SmileBinaryJsonLite.encodeObject(map);
    }

    public static java.util.Map<String, Object> smileDecode(byte[] raw) {
        return com.msp.bin.smile.SmileBinaryJsonLite.decodeObject(raw);
    }

    // -------------------------------------------------------------------------
    // 22. DJB Netstring Codec (Batch 5)
    // -------------------------------------------------------------------------

    public static byte[] netstringEncode(byte[] payload) {
        return com.msp.bin.netstring.NetstringCodec.encode(payload);
    }

    public static java.util.List<byte[]> netstringDecodeAll(byte[] data) {
        return com.msp.bin.netstring.NetstringCodec.decodeAll(data);
    }

    // -------------------------------------------------------------------------
    // 23. RFC 1055 SLIP Frame Codec (Batch 5)
    // -------------------------------------------------------------------------

    public static byte[] slipEncode(byte[] payload) {
        return com.msp.bin.slip.SlipFrameCodec.encode(payload);
    }

    public static byte[] slipDecode(byte[] frame) {
        return com.msp.bin.slip.SlipFrameCodec.decode(frame);
    }

    // -------------------------------------------------------------------------
    // 24. Length-Prefixed Frame Codec (Batch 5)
    // -------------------------------------------------------------------------

    public static com.msp.bin.lenframe.LengthPrefixedFrameCodec lengthPrefixedCodec(int headerBytes, int maxFrameSize) {
        return new com.msp.bin.lenframe.LengthPrefixedFrameCodec(headerBytes, maxFrameSize);
    }

    // -------------------------------------------------------------------------
    // 25. BitStream Writer & Reader (Batch 5)
    // -------------------------------------------------------------------------

    public static com.msp.bin.bitstream.BitStreamCodec.BitWriter bitWriter() {
        return new com.msp.bin.bitstream.BitStreamCodec.BitWriter();
    }

    public static com.msp.bin.bitstream.BitStreamCodec.BitReader bitReader(byte[] data) {
        return new com.msp.bin.bitstream.BitStreamCodec.BitReader(data);
    }

    // -------------------------------------------------------------------------
    // 26. Endian Binary Struct Packer (Batch 6)
    // -------------------------------------------------------------------------

    public static byte[] packStruct(String format, Object... values) {
        return com.msp.bin.structpack.EndianStructPacker.pack(format, values);
    }

    public static java.util.List<Number> unpackStruct(String format, byte[] data) {
        return com.msp.bin.structpack.EndianStructPacker.unpack(format, data);
    }

    // -------------------------------------------------------------------------
    // 27. FNV-1a & CityHash64-Lite (Batch 6)
    // -------------------------------------------------------------------------

    public static long fnv1a64(String utf8) {
        return com.msp.bin.fnvhash.Fnv1aHashLite.fnv1a64(utf8);
    }

    // -------------------------------------------------------------------------
    // 28. CRC-8 / CRC-16 MODBUS & CCITT (Batch 6)
    // -------------------------------------------------------------------------

    public static int crc16Modbus(byte[] data) {
        return com.msp.bin.crc16.Crc8Crc16Checksum.crc16Modbus(data);
    }

    // -------------------------------------------------------------------------
    // 29. Adler-32 & Fletcher Checksums (Batch 6)
    // -------------------------------------------------------------------------

    public static long adler32(byte[] data) {
        return com.msp.bin.fletcher.AdlerFletcherChecksum.adler32(data);
    }

    // -------------------------------------------------------------------------
    // 30. Luhn / Verhoeff / Damm Check-Digit Verifier (Batch 6)
    // -------------------------------------------------------------------------

    public static boolean isValidLuhn(String number) {
        return com.msp.bin.checkdigit.CheckDigitVerifier.isValidLuhn(number);
    }

    public static boolean isValidDamm(String number) {
        return com.msp.bin.checkdigit.CheckDigitVerifier.isValidDamm(number);
    }

    // -------------------------------------------------------------------------
    // 31. Reed-Solomon GF(2^8) Erasure Codec (Batch 7)
    // -------------------------------------------------------------------------

    public static com.msp.bin.reedsolomon.ReedSolomonGf256Codec reedSolomon(int dataShards, int parityShards) {
        return new com.msp.bin.reedsolomon.ReedSolomonGf256Codec(dataShards, parityShards);
    }

    // -------------------------------------------------------------------------
    // 32. Hamming(7,4) / SECDED(8,4) Codec (Batch 7)
    // -------------------------------------------------------------------------

    public static byte[] encodeHammingSecded(byte[] data) {
        return com.msp.bin.hamming74.HammingEcc74Codec.encodeBytesSecded(data);
    }

    public static byte[] decodeHammingSecded(byte[] encoded) {
        return com.msp.bin.hamming74.HammingEcc74Codec.decodeBytesSecded(encoded);
    }

    // -------------------------------------------------------------------------
    // 33. QR Code Matrix Generator (Batch 7)
    // -------------------------------------------------------------------------

    public static com.msp.bin.qrcode.QrCodeMatrixGenerator.QrMatrix generateQrCode(String content) {
        return com.msp.bin.qrcode.QrCodeMatrixGenerator.generate(content);
    }

    // -------------------------------------------------------------------------
    // 34. Code128-B & EAN-13 Barcode Generator (Batch 7)
    // -------------------------------------------------------------------------

    public static String encodeEan13Barcode(String digits) {
        return com.msp.bin.barcode.BarcodeCode128Ean13.encodeEan13(digits);
    }

    public static String encodeCode128B(String text) {
        return com.msp.bin.barcode.BarcodeCode128Ean13.encodeCode128B(text);
    }

    // -------------------------------------------------------------------------
    // 35. PNG Chunk & Metadata Reader (Batch 7)
    // -------------------------------------------------------------------------

    public static com.msp.bin.pngmeta.PngChunkMetadataReader.IhdrInfo readPngIhdr(byte[] pngBytes) {
        return com.msp.bin.pngmeta.PngChunkMetadataReader.readIhdr(pngBytes);
    }

    // -------------------------------------------------------------------------
    // 36–40. Batch 8 Expansion
    // -------------------------------------------------------------------------

    public static com.msp.bin.jpegexif.JpegExifHeaderReader.JpegInfo readJpegHeader(byte[] jpegBytes) {
        return com.msp.bin.jpegexif.JpegExifHeaderReader.read(jpegBytes);
    }

    public static com.msp.bin.imgprobe.ImageHeaderProber.ImageHeader probeImageHeader(byte[] imageBytes) {
        return com.msp.bin.imgprobe.ImageHeaderProber.probe(imageBytes);
    }

    public static com.msp.bin.wavriff.WavRiffHeaderCodec.WavHeader parseWavHeader(byte[] wavBytes) {
        return com.msp.bin.wavriff.WavRiffHeaderCodec.parse(wavBytes);
    }

    public static com.msp.bin.mp3id3.Mp3Id3TagReader.Id3Metadata readMp3Id3(byte[] mp3Bytes) {
        return com.msp.bin.mp3id3.Mp3Id3TagReader.read(mp3Bytes);
    }

    public static com.msp.bin.pdfinspect.PdfHeaderMetaInspector.PdfSummary inspectPdfSummary(byte[] pdfBytes) {
        return com.msp.bin.pdfinspect.PdfHeaderMetaInspector.inspect(pdfBytes);
    }

    // -------------------------------------------------------------------------
    // 41–45. Batch 9 Expansion
    // -------------------------------------------------------------------------

    public static com.msp.bin.classfile.JavaClassfileHeaderReader.ClassHeaderInfo readJavaClassfileHeader(byte[] classBytes) {
        return com.msp.bin.classfile.JavaClassfileHeaderReader.read(classBytes);
    }

    public static java.util.List<com.msp.bin.zipcd.ZipCentralDirInspector.ZipEntryMeta> inspectZipCentralDir(byte[] zipBytes) {
        return com.msp.bin.zipcd.ZipCentralDirInspector.inspect(zipBytes);
    }

    public static com.msp.bin.gziphdr.GzipMemberHeaderReader.GzipMeta readGzipMemberHeader(byte[] gzipBytes) {
        return com.msp.bin.gziphdr.GzipMemberHeaderReader.read(gzipBytes);
    }

    public static String generateKsuid(java.time.Instant timestamp, java.util.Random random) {
        return com.msp.bin.ksuidnano.KsuidNanoIdCodec.generateKsuid(timestamp, random);
    }

    public static com.msp.bin.sqids.SqidsObfuscatorLite defaultSqidsObfuscator() {
        return com.msp.bin.sqids.SqidsObfuscatorLite.defaultObfuscator();
    }

    // -------------------------------------------------------------------------
    // 46–50. Batch 10 Expansion
    // -------------------------------------------------------------------------

    public static com.msp.bin.execmagic.ExecutableMagicInspector.ExecHeader inspectExecutableMagic(byte[] data) {
        return com.msp.bin.execmagic.ExecutableMagicInspector.inspect(data);
    }

    public static String encodeShortUuidBase58(UUID uuid) {
        return com.msp.bin.shortuuid.ShortUuidBase58Codec.encode(uuid);
    }

    public static short floatToHalf16(float value) {
        return com.msp.bin.float16.Ieee754HalfFloatCodec.floatToHalf(value);
    }

    public static byte[] encodePackedBcd(String digits, boolean negative) {
        return com.msp.bin.packedbcd.PackedBcdComp3Codec.encode(digits, negative);
    }

    public static byte[] asciiToEbcdicCp037(String ascii) {
        return com.msp.bin.ebcdic.EbcdicCp037AsciiCodec.asciiToEbcdic(ascii);
    }
}
