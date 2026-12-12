# 📦 starter-binary-codec

> **Binary, Encoding, Compression & Serialization Starter Bundle — LZ4 Block Codec, Delta+ZigZag+Varint, COBS Byte Stuffing, xxHash32/xxHash64, and RFC 9562 UUIDv7/UUIDv8**

Zero-dependency Java 21 domain starter aggregating 5 single-purpose binary codec & wire-protocol modules behind the unified `BinaryCodecKit` facade.

## Included Modules
- `skill-bin-lz4-block-frame-codec` — Pure Java LZ4 raw block compressor/decompressor & length-prefixed framing
- `skill-bin-delta-zigzag-int-codec` — Time-series `int[]`/`long[]` Delta + ZigZag + LEB128 Varint compressor/decompressor
- `skill-bin-cobs-byte-stuffing-codec` — Consistent Overhead Byte Stuffing (COBS) encoder/decoder guaranteeing zero `0x00` bytes in wire frames
- `skill-bin-xxhash32-xxhash64-lite` — Fast non-cryptographic xxHash32 & xxHash64 hash functions with seed support
- `skill-bin-uuid-v7-v8-rfc9562-codec` — RFC 9562 time-ordered monotonic UUIDv7 generator, timestamp extractor, and custom UUIDv8 builder

## Gradle Dependency
```groovy
dependencies {
    implementation 'com.msp:starter-binary-codec:2.0.0'
}
```

### JitPack
```groovy
repositories {
    maven { url 'https://jitpack.io' }
}

dependencies {
    implementation 'com.github.rlaguswls13.multi-skill-plugin:starter-binary-codec:2.0.0'
}
```

## Quick Start (`BinaryCodecKit`)
```java
import com.msp.starter.bincodec.BinaryCodecKit;

import java.nio.charset.StandardCharsets;
import java.util.UUID;

// 1. LZ4 Block & Length-Prefixed Framing
byte[] raw = "telemetry-event-payload-".repeat(20).getBytes(StandardCharsets.UTF_8);
byte[] compressed = BinaryCodecKit.lz4CompressBlock(raw);
byte[] restored = BinaryCodecKit.lz4DecompressBlock(compressed, raw.length);

// 2. Time-Series Delta + ZigZag + Varint Compression
long[] timestamps = {1_733_670_000_000L, 1_733_670_001_000L, 1_733_670_002_000L};
byte[] packed = BinaryCodecKit.encodeDeltaLongs(timestamps);
long[] unpacked = BinaryCodecKit.decodeDeltaLongs(packed);

// 3. COBS Zero-0x00 Byte Stuffing for Serial / TCP Framing
byte[] wireFrame = BinaryCodecKit.cobsEncodeFrame(new byte[]{0x00, 0x11, 0x00, 0x22});
byte[] decodedPayload = BinaryCodecKit.cobsDecodeFrame(wireFrame);

// 4. xxHash32 / xxHash64 Fast Checksum & Partition Hashing
int h32 = BinaryCodecKit.xxHash32(raw, 0);
long h64 = BinaryCodecKit.xxHash64(raw, 0x2026L);

// 5. RFC 9562 Monotonic UUIDv7 & Custom UUIDv8
UUID id = BinaryCodecKit.nextUuidV7();
long createdAtMs = BinaryCodecKit.extractUuidV7Timestamp(id);
UUID customV8 = BinaryCodecKit.buildUuidV8(0x1234_5678_9ABCL, 0x001, 0x00FF_EE11_2233_4455L);
```

## Standalone JAR Extraction Guide
Each skill can also be built and dropped into any Java 21 project as a standalone zero-dependency `.jar`:
```powershell
.\gradlew.bat :modules:skill-bin-lz4-block-frame-codec:jar
.\gradlew.bat :modules:skill-bin-delta-zigzag-int-codec:jar
.\gradlew.bat :modules:skill-bin-cobs-byte-stuffing-codec:jar
.\gradlew.bat :modules:skill-bin-xxhash32-xxhash64-lite:jar
.\gradlew.bat :modules:skill-bin-uuid-v7-v8-rfc9562-codec:jar
```
Built JAR artifacts are placed under `modules/<skill-name>/build/libs/<skill-name>-2.0.0.jar`.

---

## Batch 2 Expansion (+5 Modules — Total 10 Modules)

### Additional Included Modules (Batch 2)
- `skill-bin-snappy-block-codec-lite` — Pure Java Snappy block compressor/decompressor (varint uncompressed length header, literal tags, 1/2/4-byte copy tags)
- `skill-bin-huffman-canonical-codec` — Canonical Huffman compressor/decompressor with compact code-length table header and bit-packed payload
- `skill-bin-rle-packbits-codec` — Apple/TIFF PackBits RLE compressor/decompressor (`-127..-1` repeat run, `0..127` literal run, `-128` no-op)
- `skill-bin-gorilla-float-xor-codec` — Facebook Gorilla time-series `double[]` XOR bit-stream compressor/decompressor with leading/trailing zero window reuse
- `skill-bin-bitpacking-simd-lite` — Fixed bit-width (`1..31` bits) non-negative `int[]` bit-packer/unpacker with automatic minimum bit-width calculation

### Quick Start — Batch 2 (`BinaryCodecKit`)
```java
// 6. Snappy Block Compression
byte[] snappy = BinaryCodecKit.snappyCompress(raw);
int origLen = BinaryCodecKit.snappyUncompressedLength(snappy);
byte[] snappyRestored = BinaryCodecKit.snappyDecompress(snappy);

// 7. Canonical Huffman Compression
byte[] huff = BinaryCodecKit.huffmanCompress(raw);
byte[] huffRestored = BinaryCodecKit.huffmanDecompress(huff);

// 8. Apple/TIFF PackBits RLE
byte[] rle = BinaryCodecKit.packBitsCompress(scanlineBytes);
byte[] rleRestored = BinaryCodecKit.packBitsDecompress(rle);

// 9. Facebook Gorilla Time-Series double[] XOR
double[] temps = {24.0, 24.25, 24.25, 24.5, 24.25};
byte[] gorilla = BinaryCodecKit.gorillaCompressDoubles(temps);
double[] tempsRestored = BinaryCodecKit.gorillaDecompressDoubles(gorilla);

// 10. Fixed Bit-Width (1..31 bits) int[] BitPacking
int[] buckets = {0, 3, 7, 15, 2, 9};
int bw = BinaryCodecKit.minBitWidth(buckets); // 4
byte[] bitPacked = BinaryCodecKit.bitPackInts(buckets);
int[] bucketsRestored = BinaryCodecKit.bitUnpackInts(bitPacked);
```

### Standalone JAR Extraction — Batch 2
```powershell
.\gradlew.bat :modules:skill-bin-snappy-block-codec-lite:jar
.\gradlew.bat :modules:skill-bin-huffman-canonical-codec:jar
.\gradlew.bat :modules:skill-bin-rle-packbits-codec:jar
.\gradlew.bat :modules:skill-bin-gorilla-float-xor-codec:jar
.\gradlew.bat :modules:skill-bin-bitpacking-simd-lite:jar
```
