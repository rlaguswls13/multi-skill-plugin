package com.msp.bin.snappy;

import java.io.ByteArrayOutputStream;
import java.util.Arrays;
import java.util.Objects;

/**
 * Pure Java 21 Snappy block format compressor and decompressor implementing the
 * standard Snappy block specification (varint uncompressed length header, literal tags,
 * and 1-byte / 2-byte / 4-byte copy tags) with zero external runtime dependencies.
 */
public final class SnappyBlockCodec {

    private static final int TAG_LITERAL = 0;
    private static final int TAG_COPY_1 = 1;
    private static final int TAG_COPY_2 = 2;
    private static final int TAG_COPY_4 = 3;

    private static final int MIN_MATCH = 4;
    private static final int HASH_LOG = 14;
    private static final int HASH_TABLE_SIZE = 1 << HASH_LOG;
    private static final int HASH_MULTIPLIER = 0x1E35A7BD;

    private SnappyBlockCodec() {
    }

    /**
     * Reads the uncompressed length header (unsigned LEB128 varint) from a Snappy-compressed block.
     *
     * @param compressed Snappy-compressed byte array
     * @return declared uncompressed byte length
     */
    public static int uncompressedLength(byte[] compressed) {
        Objects.requireNonNull(compressed, "compressed must not be null");
        if (compressed.length == 0) {
            throw new IllegalArgumentException("Snappy input is empty; missing uncompressed length varint");
        }
        long[] res = readVarint(compressed, 0);
        return (int) res[0];
    }

    /**
     * Compresses {@code src} using the standard Snappy block format.
     *
     * @param src uncompressed bytes
     * @return Snappy-compressed block bytes
     */
    public static byte[] compress(byte[] src) {
        Objects.requireNonNull(src, "src must not be null");
        int len = src.length;
        ByteArrayOutputStream out = new ByteArrayOutputStream(Math.max(16, len / 2 + 16));
        writeVarint(out, len);

        if (len == 0) {
            return out.toByteArray();
        }
        if (len < MIN_MATCH) {
            emitLiteral(out, src, 0, len);
            return out.toByteArray();
        }

        int[] hashTable = new int[HASH_TABLE_SIZE];
        Arrays.fill(hashTable, -1);

        int nextEmit = 0;
        int ip = 0;
        int ipLimit = len - MIN_MATCH;

        while (ip <= ipLimit) {
            int seq = readIntLE(src, ip);
            int hash = hash4(seq);
            int candidate = hashTable[hash];
            hashTable[hash] = ip;

            if (candidate >= 0 && candidate < ip && readIntLE(src, candidate) == seq) {
                if (ip > nextEmit) {
                    emitLiteral(out, src, nextEmit, ip - nextEmit);
                }

                int matchLen = MIN_MATCH;
                while (ip + matchLen < len && src[candidate + matchLen] == src[ip + matchLen]) {
                    matchLen++;
                }

                int offset = ip - candidate;
                emitCopy(out, offset, matchLen);

                ip += matchLen;
                nextEmit = ip;
                if (ip <= ipLimit) {
                    int prevHash = hash4(readIntLE(src, ip - 1));
                    hashTable[prevHash] = ip - 1;
                }
            } else {
                ip++;
            }
        }

        if (nextEmit < len) {
            emitLiteral(out, src, nextEmit, len - nextEmit);
        }

        return out.toByteArray();
    }

    /**
     * Decompresses a Snappy block back to its original bytes.
     *
     * @param compressed Snappy-compressed block bytes
     * @return decompressed original bytes
     */
    public static byte[] decompress(byte[] compressed) {
        Objects.requireNonNull(compressed, "compressed must not be null");
        if (compressed.length == 0) {
            throw new IllegalArgumentException("Snappy input is empty");
        }

        long[] header = readVarint(compressed, 0);
        int uncompressedLen = (int) header[0];
        int inPos = (int) header[1];

        byte[] out = new byte[uncompressedLen];
        int outPos = 0;

        while (inPos < compressed.length) {
            int tag = compressed[inPos++] & 0xFF;
            int tagType = tag & 0x03;

            if (tagType == TAG_LITERAL) {
                int lenCode = tag >>> 2;
                int literalLen;
                if (lenCode < 60) {
                    literalLen = lenCode + 1;
                } else {
                    int extraBytes = lenCode - 59; // 1..4
                    if (inPos + extraBytes > compressed.length) {
                        throw new IllegalArgumentException("Truncated Snappy literal length");
                    }
                    long rawLen = 0;
                    for (int i = 0; i < extraBytes; i++) {
                        rawLen |= ((long) (compressed[inPos++] & 0xFF)) << (8 * i);
                    }
                    rawLen += 1L;
                    if (rawLen <= 0 || rawLen > Integer.MAX_VALUE) {
                        throw new IllegalArgumentException("Invalid Snappy literal length: " + rawLen);
                    }
                    literalLen = (int) rawLen;
                }

                if (inPos + literalLen > compressed.length) {
                    throw new IllegalArgumentException("Truncated Snappy literal payload");
                }
                if (outPos + literalLen > uncompressedLen) {
                    throw new IllegalArgumentException("Snappy literal exceeds declared uncompressed length");
                }
                System.arraycopy(compressed, inPos, out, outPos, literalLen);
                inPos += literalLen;
                outPos += literalLen;
            } else {
                int copyLen;
                long offset;
                if (tagType == TAG_COPY_1) {
                    if (inPos >= compressed.length) {
                        throw new IllegalArgumentException("Truncated Snappy 1-byte copy offset");
                    }
                    copyLen = ((tag >>> 2) & 0x07) + 4;
                    offset = ((tag & 0xE0) << 3) | (compressed[inPos++] & 0xFF);
                } else if (tagType == TAG_COPY_2) {
                    if (inPos + 2 > compressed.length) {
                        throw new IllegalArgumentException("Truncated Snappy 2-byte copy offset");
                    }
                    copyLen = (tag >>> 2) + 1;
                    offset = (compressed[inPos] & 0xFF) | ((compressed[inPos + 1] & 0xFF) << 8);
                    inPos += 2;
                } else {
                    // TAG_COPY_4
                    if (inPos + 4 > compressed.length) {
                        throw new IllegalArgumentException("Truncated Snappy 4-byte copy offset");
                    }
                    copyLen = (tag >>> 2) + 1;
                    offset = (compressed[inPos] & 0xFFL)
                            | ((compressed[inPos + 1] & 0xFFL) << 8)
                            | ((compressed[inPos + 2] & 0xFFL) << 16)
                            | ((compressed[inPos + 3] & 0xFFL) << 24);
                    inPos += 4;
                }

                if (offset <= 0 || offset > outPos) {
                    throw new IllegalArgumentException("Invalid Snappy copy offset: " + offset + " at outPos=" + outPos);
                }
                if (outPos + copyLen > uncompressedLen) {
                    throw new IllegalArgumentException("Snappy copy exceeds declared uncompressed length");
                }

                int copySrc = outPos - (int) offset;
                for (int i = 0; i < copyLen; i++) {
                    out[outPos++] = out[copySrc++];
                }
            }
        }

        if (outPos != uncompressedLen) {
            throw new IllegalArgumentException(
                    "Snappy decompressed length mismatch: expected=" + uncompressedLen + ", actual=" + outPos);
        }

        return out;
    }

    private static void emitLiteral(ByteArrayOutputStream out, byte[] src, int offset, int length) {
        int n = length - 1;
        if (n < 60) {
            out.write((n << 2) | TAG_LITERAL);
        } else if (n < 256) {
            out.write((60 << 2) | TAG_LITERAL);
            out.write(n & 0xFF);
        } else if (n < 65_536) {
            out.write((61 << 2) | TAG_LITERAL);
            out.write(n & 0xFF);
            out.write((n >>> 8) & 0xFF);
        } else if (n < 16_777_216) {
            out.write((62 << 2) | TAG_LITERAL);
            out.write(n & 0xFF);
            out.write((n >>> 8) & 0xFF);
            out.write((n >>> 16) & 0xFF);
        } else {
            out.write((63 << 2) | TAG_LITERAL);
            out.write(n & 0xFF);
            out.write((n >>> 8) & 0xFF);
            out.write((n >>> 16) & 0xFF);
            out.write((n >>> 24) & 0xFF);
        }
        out.write(src, offset, length);
    }

    private static void emitCopy(ByteArrayOutputStream out, int offset, int length) {
        int remaining = length;
        while (remaining > 0) {
            if (offset < 2048 && remaining >= 4 && remaining <= 11) {
                int tag = TAG_COPY_1 | ((remaining - 4) << 2) | ((offset >>> 3) & 0xE0);
                out.write(tag);
                out.write(offset & 0xFF);
                return;
            }
            int chunk = Math.min(remaining, 64);
            if (offset < 65_536) {
                out.write(TAG_COPY_2 | ((chunk - 1) << 2));
                out.write(offset & 0xFF);
                out.write((offset >>> 8) & 0xFF);
            } else {
                out.write(TAG_COPY_4 | ((chunk - 1) << 2));
                out.write(offset & 0xFF);
                out.write((offset >>> 8) & 0xFF);
                out.write((offset >>> 16) & 0xFF);
                out.write((offset >>> 24) & 0xFF);
            }
            remaining -= chunk;
        }
    }

    private static void writeVarint(ByteArrayOutputStream out, int value) {
        int v = value;
        while ((v & ~0x7F) != 0) {
            out.write((v & 0x7F) | 0x80);
            v >>>= 7;
        }
        out.write(v);
    }

    private static long[] readVarint(byte[] data, int startPos) {
        long result = 0;
        int shift = 0;
        int pos = startPos;
        while (pos < data.length && shift <= 28) {
            int b = data[pos++] & 0xFF;
            result |= ((long) (b & 0x7F)) << shift;
            if ((b & 0x80) == 0) {
                if (result > Integer.MAX_VALUE) {
                    throw new IllegalArgumentException("Snappy uncompressed length exceeds Integer.MAX_VALUE");
                }
                return new long[]{result, pos};
            }
            shift += 7;
        }
        throw new IllegalArgumentException("Malformed or truncated Snappy varint header");
    }

    private static int readIntLE(byte[] src, int pos) {
        return (src[pos] & 0xFF)
                | ((src[pos + 1] & 0xFF) << 8)
                | ((src[pos + 2] & 0xFF) << 16)
                | ((src[pos + 3] & 0xFF) << 24);
    }

    private static int hash4(int seq) {
        return (seq * HASH_MULTIPLIER) >>> (32 - HASH_LOG);
    }
}
