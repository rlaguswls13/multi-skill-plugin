package com.msp.bin.lz4;

import java.util.Arrays;
import java.util.Objects;

/**
 * Pure Java 21 LZ4 block compressor and decompressor implementing the standard
 * LZ4 block format (token literal-len/match-len, 2-byte little-endian offset,
 * extra length bytes) with zero external runtime dependencies.
 */
public final class Lz4BlockCodec {

    private static final int MIN_MATCH = 4;
    private static final int LAST_LITERALS = 5;
    private static final int MFLIMIT = 12;
    private static final int MAX_OFFSET = 65_535;
    private static final int HASH_LOG = 14;
    private static final int HASH_TABLE_SIZE = 1 << HASH_LOG;
    private static final int HASH_MULTIPLIER = -1640531535; // 2654435761 (0x9E3779B1)

    private Lz4BlockCodec() {
    }

    /**
     * Returns the worst-case compressed size in bytes for an input of {@code inputLength} bytes.
     */
    public static int maxCompressedLength(int inputLength) {
        if (inputLength < 0) {
            throw new IllegalArgumentException("inputLength must be >= 0, got: " + inputLength);
        }
        return inputLength + (inputLength / 255) + 16;
    }

    /**
     * Compresses {@code src} into a raw LZ4 block.
     *
     * @param src uncompressed input bytes
     * @return standard LZ4 raw block bytes (empty array if {@code src} is empty)
     */
    public static byte[] compressBlock(byte[] src) {
        Objects.requireNonNull(src, "src must not be null");
        int srcLen = src.length;
        if (srcLen == 0) {
            return new byte[0];
        }

        byte[] out = new byte[maxCompressedLength(srcLen)];
        int outPos = 0;

        if (srcLen < MFLIMIT + 1) {
            outPos = emitLastLiterals(src, 0, srcLen, out, outPos);
            return Arrays.copyOf(out, outPos);
        }

        int[] hashTable = new int[HASH_TABLE_SIZE];
        Arrays.fill(hashTable, -1);

        int anchor = 0;
        int pos = 0;
        int mfLimit = srcLen - MFLIMIT;
        int matchLimit = srcLen - LAST_LITERALS;

        while (pos <= mfLimit) {
            int seq = readIntLE(src, pos);
            int hash = hash4(seq);
            int candidate = hashTable[hash];
            hashTable[hash] = pos;

            if (candidate >= 0) {
                int offset = pos - candidate;
                if (offset > 0 && offset <= MAX_OFFSET && readIntLE(src, candidate) == seq) {
                    int matchLen = MIN_MATCH;
                    while (pos + matchLen < matchLimit
                            && src[candidate + matchLen] == src[pos + matchLen]) {
                        matchLen++;
                    }

                    int literalLen = pos - anchor;
                    int tokenPos = outPos++;
                    int litToken = Math.min(literalLen, 15);
                    if (literalLen >= 15) {
                        outPos = writeExtraLength(out, outPos, literalLen - 15);
                    }

                    System.arraycopy(src, anchor, out, outPos, literalLen);
                    outPos += literalLen;

                    out[outPos++] = (byte) (offset & 0xFF);
                    out[outPos++] = (byte) ((offset >>> 8) & 0xFF);

                    int matchCode = matchLen - MIN_MATCH;
                    int matchToken = Math.min(matchCode, 15);
                    out[tokenPos] = (byte) ((litToken << 4) | matchToken);
                    if (matchCode >= 15) {
                        outPos = writeExtraLength(out, outPos, matchCode - 15);
                    }

                    pos += matchLen;
                    anchor = pos;

                    if (pos - 2 >= 0 && pos - 2 <= mfLimit) {
                        hashTable[hash4(readIntLE(src, pos - 2))] = pos - 2;
                    }
                    continue;
                }
            }
            pos++;
        }

        outPos = emitLastLiterals(src, anchor, srcLen - anchor, out, outPos);
        return Arrays.copyOf(out, outPos);
    }

    /**
     * Decompresses a standard raw LZ4 block into an output array of exact {@code expectedUncompressedLength}.
     *
     * @param compressed                 raw LZ4 block bytes
     * @param expectedUncompressedLength exact original uncompressed length in bytes
     * @return decompressed bytes
     * @throws IllegalArgumentException if the compressed block is malformed, truncated, or length mismatches
     */
    public static byte[] decompressBlock(byte[] compressed, int expectedUncompressedLength) {
        Objects.requireNonNull(compressed, "compressed must not be null");
        if (expectedUncompressedLength < 0) {
            throw new IllegalArgumentException(
                    "expectedUncompressedLength must be >= 0, got: " + expectedUncompressedLength);
        }
        if (expectedUncompressedLength == 0) {
            if (compressed.length != 0) {
                throw new IllegalArgumentException(
                        "Expected empty compressed block for 0 uncompressed length, got " + compressed.length + " bytes");
            }
            return new byte[0];
        }
        if (compressed.length == 0) {
            throw new IllegalArgumentException("Compressed block is empty but expected " + expectedUncompressedLength + " bytes");
        }

        byte[] out = new byte[expectedUncompressedLength];
        int inPos = 0;
        int outPos = 0;
        int inLen = compressed.length;

        while (inPos < inLen) {
            int token = compressed[inPos++] & 0xFF;

            // 1. Literal length
            int literalLen = token >>> 4;
            if (literalLen == 15) {
                int extra;
                do {
                    if (inPos >= inLen) {
                        throw new IllegalArgumentException("Truncated LZ4 literal extra length at offset " + inPos);
                    }
                    extra = compressed[inPos++] & 0xFF;
                    literalLen += extra;
                    if (literalLen < 0) {
                        throw new IllegalArgumentException("LZ4 literal length overflow");
                    }
                } while (extra == 255);
            }

            if (literalLen > inLen - inPos) {
                throw new IllegalArgumentException(
                        "Truncated LZ4 literals: need " + literalLen + " bytes, remaining " + (inLen - inPos));
            }
            if (literalLen > expectedUncompressedLength - outPos) {
                throw new IllegalArgumentException(
                        "LZ4 literal overflow: output exceeds expected length " + expectedUncompressedLength);
            }

            System.arraycopy(compressed, inPos, out, outPos, literalLen);
            inPos += literalLen;
            outPos += literalLen;

            // Last sequence ends immediately after literals
            if (inPos == inLen) {
                break;
            }

            // 2. Match offset (2-byte little-endian)
            if (inPos + 2 > inLen) {
                throw new IllegalArgumentException("Truncated LZ4 match offset at offset " + inPos);
            }
            int offset = (compressed[inPos++] & 0xFF) | ((compressed[inPos++] & 0xFF) << 8);
            if (offset == 0 || offset > outPos) {
                throw new IllegalArgumentException(
                        "Invalid LZ4 match offset: " + offset + " (current output position: " + outPos + ")");
            }

            // 3. Match length
            int matchLen = (token & 0x0F) + MIN_MATCH;
            if ((token & 0x0F) == 15) {
                int extra;
                do {
                    if (inPos >= inLen) {
                        throw new IllegalArgumentException("Truncated LZ4 match extra length at offset " + inPos);
                    }
                    extra = compressed[inPos++] & 0xFF;
                    matchLen += extra;
                    if (matchLen < 0) {
                        throw new IllegalArgumentException("LZ4 match length overflow");
                    }
                } while (extra == 255);
            }

            if (matchLen > expectedUncompressedLength - outPos) {
                throw new IllegalArgumentException(
                        "LZ4 match overflow: output exceeds expected length " + expectedUncompressedLength);
            }

            int matchPos = outPos - offset;
            if (offset >= matchLen) {
                System.arraycopy(out, matchPos, out, outPos, matchLen);
                outPos += matchLen;
            } else {
                // Overlapping RLE-style copy must copy byte-by-byte
                for (int i = 0; i < matchLen; i++) {
                    out[outPos++] = out[matchPos++];
                }
            }
        }

        if (outPos != expectedUncompressedLength) {
            throw new IllegalArgumentException(
                    "LZ4 decompressed length mismatch: expected " + expectedUncompressedLength + ", actual " + outPos);
        }
        return out;
    }

    /**
     * Convenience framing helper: prepends a 4-byte little-endian original length header
     * followed by the raw LZ4 block so callers do not have to store the original length separately.
     */
    public static byte[] compressWithLengthPrefix(byte[] src) {
        Objects.requireNonNull(src, "src must not be null");
        byte[] block = compressBlock(src);
        byte[] framed = new byte[4 + block.length];
        int len = src.length;
        framed[0] = (byte) (len & 0xFF);
        framed[1] = (byte) ((len >>> 8) & 0xFF);
        framed[2] = (byte) ((len >>> 16) & 0xFF);
        framed[3] = (byte) ((len >>> 24) & 0xFF);
        System.arraycopy(block, 0, framed, 4, block.length);
        return framed;
    }

    /**
     * Decompresses a payload produced by {@link #compressWithLengthPrefix(byte[])}.
     */
    public static byte[] decompressWithLengthPrefix(byte[] framed) {
        Objects.requireNonNull(framed, "framed must not be null");
        if (framed.length < 4) {
            throw new IllegalArgumentException("Framed LZ4 data must be at least 4 bytes, got: " + framed.length);
        }
        int expectedLen = (framed[0] & 0xFF)
                | ((framed[1] & 0xFF) << 8)
                | ((framed[2] & 0xFF) << 16)
                | ((framed[3] & 0xFF) << 24);
        if (expectedLen < 0) {
            throw new IllegalArgumentException("Invalid negative uncompressed length header: " + expectedLen);
        }
        byte[] block = Arrays.copyOfRange(framed, 4, framed.length);
        return decompressBlock(block, expectedLen);
    }

    private static int emitLastLiterals(byte[] src, int anchor, int literalLen, byte[] out, int outPos) {
        int litToken = Math.min(literalLen, 15);
        out[outPos++] = (byte) (litToken << 4);
        if (literalLen >= 15) {
            outPos = writeExtraLength(out, outPos, literalLen - 15);
        }
        System.arraycopy(src, anchor, out, outPos, literalLen);
        return outPos + literalLen;
    }

    private static int writeExtraLength(byte[] out, int outPos, int remaining) {
        while (remaining >= 255) {
            out[outPos++] = (byte) 0xFF;
            remaining -= 255;
        }
        out[outPos++] = (byte) remaining;
        return outPos;
    }

    private static int readIntLE(byte[] buf, int pos) {
        return (buf[pos] & 0xFF)
                | ((buf[pos + 1] & 0xFF) << 8)
                | ((buf[pos + 2] & 0xFF) << 16)
                | ((buf[pos + 3] & 0xFF) << 24);
    }

    private static int hash4(int value) {
        return (value * HASH_MULTIPLIER) >>> (32 - HASH_LOG);
    }
}
