# 📦 starter-binary-codec

> **Binary, Encoding, Compression & Serialization Starter Bundle (15 Modules)** — LZ4, Delta+ZigZag+Varint, COBS, xxHash32/64, UUIDv7/v8, Snappy, Canonical Huffman, PackBits RLE, Gorilla Float XOR, Fixed Bit-Width BitPacking, Elias Gamma/Delta/Golomb-Rice, Fast Base36/Base64URL, Ascii85/Z85/RFC1924 Base85, Bech32/Bech32m, and UUEncode/XXEncode

Zero-dependency Java 21 domain starter aggregating 15 single-purpose binary codec & wire-protocol modules behind the unified `BinaryCodecKit` facade.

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

---

## Batch 3 Expansion (+5 Modules — Total 15 Modules)

### Additional Included Modules (Batch 3)
- `skill-bin-elias-gamma-delta-codec` — Bit-level Elias Gamma, Elias Delta, Golomb-Rice (`M = 2^k`), and General Golomb variable-length integer stream codec
- `skill-bin-base36-base64url-fast` — Zero-padding RFC 4648 Base64URL (`byte[]`, `long`) and Base36 (`long`, `BigInteger`, leading-zero-preserving `byte[]`) fast codec
- `skill-bin-base85-ascii85-rfc1924` — Adobe Ascii85 (`z` zero-compression & `<~...~>` framing), ZeroMQ Z85 (RFC 32), and RFC 1924 Base85 binary-to-text codec
- `skill-bin-bech32-bech32m-codec` — BIP-173 Bech32 & BIP-350 Bech32m polymod error-detecting address codec with 8-to-5/5-to-8 bit conversion and SegWit v0/v1..v16 helper
- `skill-bin-uuencode-xxencode-codec` — Legacy UUEncode & XXEncode binary-to-text codec with `begin <mode> <filename> ... end` framing and 45-byte line-length encoding

### Quick Start — Batch 3 (`BinaryCodecKit`)
```java
import com.msp.bin.bech32.Bech32Codec;
import com.msp.bin.uuxx.UuXxCodec;

// 11. Elias Gamma / Elias Delta / Golomb-Rice Variable-Length Integer Streams
byte[] gamma = BinaryCodecKit.eliasGammaEncode(new int[]{1, 2, 4, 9, 17});
int[] gammaOut = BinaryCodecKit.eliasGammaDecode(gamma);
byte[] rice = BinaryCodecKit.golombRiceEncode(new int[]{0, 1, 3, 7, 12}, 3);
int[] riceOut = BinaryCodecKit.golombRiceDecode(rice);

// 12. Zero-Padding Base64URL & Leading-Zero-Preserving Base36
String b64u = BinaryCodecKit.base64UrlEncode(raw);
byte[] b64uRestored = BinaryCodecKit.base64UrlDecode(b64u);
String b36 = BinaryCodecKit.base36Encode(new byte[]{0x00, 0x00, 0x01, 0x2A});
byte[] b36Restored = BinaryCodecKit.base36DecodeBytes(b36);

// 13. Ascii85 / ZeroMQ Z85 / RFC 1924 Base85
String a85 = BinaryCodecKit.ascii85EncodeFramed(raw);
String z85 = BinaryCodecKit.z85Encode(new byte[8]); // length multiple of 4
String rfc1924 = BinaryCodecKit.rfc1924Encode(raw);

// 14. BIP-173 Bech32 & BIP-350 Bech32m / SegWit Address Codec
String bech32m = BinaryCodecKit.bech32EncodeBytes("msp", raw, Bech32Codec.Encoding.BECH32M);
String taproot = BinaryCodecKit.segWitEncode("bc", 1, witnessProgram32Bytes);
Bech32Codec.SegWitAddress parsed = BinaryCodecKit.segWitDecode(taproot);

// 15. Legacy UUEncode & XXEncode
String uu = BinaryCodecKit.uuEncode(raw, "firmware.bin", "644");
UuXxCodec.DecodedFile uuFile = BinaryCodecKit.uuDecode(uu);
String xx = BinaryCodecKit.xxEncode(raw, "firmware.bin", "755");
UuXxCodec.DecodedFile xxFile = BinaryCodecKit.xxDecode(xx);
```

### Standalone JAR Extraction — Batch 3
```powershell
.\gradlew.bat :modules:skill-bin-elias-gamma-delta-codec:jar
.\gradlew.bat :modules:skill-bin-base36-base64url-fast:jar
.\gradlew.bat :modules:skill-bin-base85-ascii85-rfc1924:jar
.\gradlew.bat :modules:skill-bin-bech32-bech32m-codec:jar
.\gradlew.bat :modules:skill-bin-uuencode-xxencode-codec:jar
```


---

## Batch 4 Extended Modules (16–20 — Total 20 Modules)
- `skill-bin-quoted-printable-rfc2045` (`com.msp.bin.qp`) — RFC 2045 Quoted-Printable encoder/decoder
- `skill-bin-protobuf-wire-raw-codec` (`com.msp.bin.pbwire`) — Schema-less Protobuf wire format encoder/decoder
- `skill-bin-avro-zigzag-binary-lite` (`com.msp.bin.avro`) — Apache Avro ZigZag binary primitive codec
- `skill-bin-bson-document-codec-lite` (`com.msp.bin.bson`) — BSON 1.1 binary document codec
- `skill-bin-ubjson-binary-codec` (`com.msp.bin.ubjson`) — UBJSON Draft 12 universal binary JSON codec


---

## Batch 5 확장 모듈 (+5개 → 총 25모듈 통합)

| # | 모듈명 | 핵심 클래스 | 주요 기능 |
| :---: | --- | --- | --- |
| 21 | `skill-bin-smile-binary-json-lite` | `SmileBinaryJsonLite` | Smile 바이너리 JSON 헤더/객체 경량 코덱 |
| 22 | `skill-bin-netstring-djb-codec` | `NetstringCodec` | DJB Netstring (`<len>:<data>,`) 인코더/디코더 |
| 23 | `skill-bin-slip-rfc1055-frame-codec` | `SlipFrameCodec` | RFC 1055 SLIP 바이트 스터핑 프레임 코덱 |
| 24 | `skill-bin-length-prefixed-frame-codec` | `LengthPrefixedFrameCodec` | 2/4바이트 길이 프리픽스 TCP 프레임 코덱 |
| 25 | `skill-bin-bit-reader-writer-stream` | `BitStreamCodec` | 임의 비트 폭(1~64bit) MSB 비트 스트림 코덱 |


## Batch 6 추가 모듈 (총 30개 모듈)
- `skill-bin-endian-struct-packer`: Python `struct.pack/unpack` 스타일 빅/리틀 엔디언 바이너리 패커 (`BinaryCodecKit.packStruct()`, `unpackStruct()`)
- `skill-bin-fnv1a-cityhash-lite`: FNV-1a 32/64-bit 및 고속 64-bit 비암호화 해시 (`BinaryCodecKit.fnv1a64()`)
- `skill-bin-crc8-crc16-modbus-ccitt`: CRC-8/SMBus, CRC-16/MODBUS, CRC-16/CCITT-FALSE 체크섬 (`BinaryCodecKit.crc16Modbus()`)
- `skill-bin-adler32-fletcher-checksum`: Adler-32 / Fletcher-16 / Fletcher-32 체크섬 (`BinaryCodecKit.adler32()`)
- `skill-bin-luhn-verhoeff-damm-check`: Luhn / Verhoeff / Damm 체크디지트 생성·검증기 (`BinaryCodecKit.isValidLuhn()`, `isValidDamm()`)

## Batch 7 Expansion (Modules #31–#35)
- `skill-bin-reed-solomon-gf256-lite`: `BinaryCodecKit.reedSolomon(k, m)` — GF(2^8) Reed-Solomon 소거/오류 정정 부호 코덱
- `skill-bin-hamming-ecc-74-codec`: `BinaryCodecKit.encodeHammingSecded(...)` / `decodeHammingSecded(...)` — Hamming(7,4)/SECDED 오류 정정 코덱
- `skill-bin-qr-code-matrix-generator`: `BinaryCodecKit.generateQrCode(content)` — 순수 Java QR Code 매트릭스 및 SVG 생성기
- `skill-bin-barcode-code128-ean13`: `BinaryCodecKit.encodeEan13Barcode(...)` / `encodeCode128B(...)` — Code128 / EAN-13 바코드 비트패턴 및 SVG 생성기
- `skill-bin-png-chunk-metadata-reader`: `BinaryCodecKit.readPngIhdr(pngBytes)` — PNG 청크(IHDR/tEXt/IEND) CRC 검증·메타데이터 파서/스트리퍼


## Batch 8 Expansion (Modules #36–#40)
- `skill-bin-jpeg-exif-header-reader`: `BinaryCodecKit.readJpegHeader(...)` — JPEG SOF0/SOF2 해상도 및 EXIF APP1 헤더 리더
- `skill-bin-gif-webp-header-prober`: `BinaryCodecKit.probeImageHeader(...)` — GIF/WebP/BMP/ICO 매직바이트 및 크기 프로버
- `skill-bin-wav-riff-header-codec`: `BinaryCodecKit.parseWavHeader(...)` — RIFF/WAV 44바이트 PCM 헤더 인코더/파서 및 재생시간 계산기
- `skill-bin-mp3-id3v2-tag-reader`: `BinaryCodecKit.readMp3Id3(...)` — MP3 ID3v1 / ID3v2.3 메타데이터 프레임 리더 & 빌더
- `skill-bin-pdf-trailer-xref-inspector`: `BinaryCodecKit.inspectPdfSummary(...)` — PDF 버전·페이지 수·xref·메타데이터 경량 인스펙터

## Batch 9 Expansion (Modules #41–#45)
- `skill-bin-java-classfile-header-reader`: `BinaryCodecKit.readJavaClassfileHeader(...)` — JVM `.class` 바이트코드 버전·상수풀·클래스명 파서
- `skill-bin-zip-central-dir-inspector`: `BinaryCodecKit.inspectZipCentralDir(...)` — 압축 해제 없는 ZIP Central Directory 엔트리 고속 검사기
- `skill-bin-gzip-member-header-reader`: `BinaryCodecKit.readGzipMemberHeader(...)` — RFC 1952 GZIP 헤더·원본파일명·ISIZE 메타 리더
- `skill-bin-ksuid-nanoid-generator`: `BinaryCodecKit.generateKsuid(...)` — Segment KSUID 및 URL-safe NanoID 생성·디코더
- `skill-bin-sqids-hashids-obfuscator`: `BinaryCodecKit.defaultSqidsObfuscator()` — 정수 ID ↔ 짧은 문자열 Sqids 양방향 난독화 코덱

## Batch 10 Expansion (Modules #46–#50 — 50 Modules Complete)
- `skill-bin-elf-pe-magic-inspector`: `BinaryCodecKit.inspectExecutableMagic(...)` — ELF/PE/Mach-O/WASM/Class 매직 헤더 인스펙터
- `skill-bin-short-uuid-base58-codec`: `BinaryCodecKit.encodeShortUuidBase58(...)` — 비트코인 Base58 기반 Short UUID 양방향 코덱
- `skill-bin-ieee754-half-float16-codec`: `BinaryCodecKit.floatToHalf16(...)` — IEEE 754 binary16 반정밀도 부동소수점 코덱
- `skill-bin-bcd-packed-decimal-codec`: `BinaryCodecKit.encodePackedBcd(...)` — IBM COMP-3 Packed BCD 고정소수점 코덱
- `skill-bin-ebcdic-ascii-table-codec`: `BinaryCodecKit.asciiToEbcdicCp037(...)` — 명시적 256-엔트리 CP037 EBCDIC↔ASCII 코덱
