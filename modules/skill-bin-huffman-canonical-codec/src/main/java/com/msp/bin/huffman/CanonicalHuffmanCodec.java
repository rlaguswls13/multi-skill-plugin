package com.msp.bin.huffman;

import java.io.ByteArrayOutputStream;
import java.util.Arrays;
import java.util.Objects;
import java.util.PriorityQueue;

/**
 * Pure Java 21 Canonical Huffman compressor and decompressor.
 * <p>
 * Wire format:
 * <ol>
 *   <li>4-byte big-endian unsigned/non-negative {@code originalLength}</li>
 *   <li>If {@code originalLength > 0}:
 *     <ul>
 *       <li>1 byte: {@code symbolCount - 1} (representing 1..256 distinct symbols)</li>
 *       <li>{@code symbolCount} pairs of {@code (symbol: u8, codeLength: u8)} in ascending symbol order</li>
 *       <li>MSB-first bit-packed canonical Huffman payload (zero-padded to byte boundary)</li>
 *     </ul>
 *   </li>
 * </ol>
 */
public final class CanonicalHuffmanCodec {

    private static final int ALPHABET_SIZE = 256;
    private static final int MAX_CODE_LENGTH = 56;

    private CanonicalHuffmanCodec() {
    }

    /**
     * Computes canonical Huffman code lengths (0 for absent symbols, 1..56 for present symbols)
     * for the given input byte array.
     *
     * @param data input bytes
     * @return 256-element array of code lengths indexed by unsigned byte value (0..255)
     */
    public static int[] computeCodeLengths(byte[] data) {
        Objects.requireNonNull(data, "data must not be null");
        int[] codeLengths = new int[ALPHABET_SIZE];
        if (data.length == 0) {
            return codeLengths;
        }

        long[] freq = new long[ALPHABET_SIZE];
        for (byte b : data) {
            freq[b & 0xFF]++;
        }

        PriorityQueue<Node> pq = new PriorityQueue<>();
        int nextId = 0;
        for (int s = 0; s < ALPHABET_SIZE; s++) {
            if (freq[s] > 0) {
                pq.add(new Node(s, freq[s], nextId++, null, null));
            }
        }

        if (pq.size() == 1) {
            codeLengths[pq.peek().symbol] = 1;
            return codeLengths;
        }

        while (pq.size() > 1) {
            Node left = pq.poll();
            Node right = pq.poll();
            pq.add(new Node(-1, left.freq + right.freq, nextId++, left, right));
        }

        assignDepths(pq.peek(), 0, codeLengths);
        return codeLengths;
    }

    /**
     * Compresses {@code data} using Canonical Huffman coding.
     *
     * @param data uncompressed bytes
     * @return compressed bytes with compact canonical header
     */
    public static byte[] compress(byte[] data) {
        Objects.requireNonNull(data, "data must not be null");
        int len = data.length;
        if (len == 0) {
            return new byte[]{0, 0, 0, 0};
        }

        int[] codeLengths = computeCodeLengths(data);
        int symbolCount = 0;
        for (int cl : codeLengths) {
            if (cl > 0) {
                symbolCount++;
            }
        }

        long[] canonicalCodes = buildCanonicalCodes(codeLengths);

        ByteArrayOutputStream out = new ByteArrayOutputStream(Math.max(16, len / 2 + symbolCount * 2 + 8));
        // 4-byte big-endian original length
        out.write((len >>> 24) & 0xFF);
        out.write((len >>> 16) & 0xFF);
        out.write((len >>> 8) & 0xFF);
        out.write(len & 0xFF);

        // 1-byte (symbolCount - 1)
        out.write((symbolCount - 1) & 0xFF);
        // Compact code-length table: (symbol, codeLength) pairs
        for (int s = 0; s < ALPHABET_SIZE; s++) {
            if (codeLengths[s] > 0) {
                out.write(s);
                out.write(codeLengths[s]);
            }
        }

        // MSB-first bit writer
        long bitBuffer = 0L;
        int bitCount = 0;
        for (byte b : data) {
            int sym = b & 0xFF;
            int cl = codeLengths[sym];
            long code = canonicalCodes[sym];
            bitBuffer = (bitBuffer << cl) | code;
            bitCount += cl;
            while (bitCount >= 8) {
                bitCount -= 8;
                out.write((int) ((bitBuffer >>> bitCount) & 0xFF));
            }
        }
        if (bitCount > 0) {
            out.write((int) ((bitBuffer << (8 - bitCount)) & 0xFF));
        }

        return out.toByteArray();
    }

    /**
     * Decompresses a Canonical Huffman byte stream produced by {@link #compress(byte[])}.
     *
     * @param compressed compressed bytes
     * @return restored original bytes
     */
    public static byte[] decompress(byte[] compressed) {
        Objects.requireNonNull(compressed, "compressed must not be null");
        if (compressed.length < 4) {
            throw new IllegalArgumentException("Truncated Huffman header: expected at least 4 bytes");
        }

        int originalLen = ((compressed[0] & 0xFF) << 24)
                | ((compressed[1] & 0xFF) << 16)
                | ((compressed[2] & 0xFF) << 8)
                | (compressed[3] & 0xFF);

        if (originalLen < 0) {
            throw new IllegalArgumentException("Invalid negative original length: " + originalLen);
        }
        if (originalLen == 0) {
            if (compressed.length != 4) {
                throw new IllegalArgumentException("Unexpected trailing bytes for empty Huffman payload");
            }
            return new byte[0];
        }

        if (compressed.length < 5) {
            throw new IllegalArgumentException("Truncated Huffman symbol count");
        }

        int pos = 4;
        int symbolCount = (compressed[pos++] & 0xFF) + 1;
        if (pos + symbolCount * 2 > compressed.length) {
            throw new IllegalArgumentException("Truncated Huffman code-length table");
        }

        int[] codeLengths = new int[ALPHABET_SIZE];
        int maxLen = 0;
        for (int i = 0; i < symbolCount; i++) {
            int sym = compressed[pos++] & 0xFF;
            int cl = compressed[pos++] & 0xFF;
            if (cl <= 0 || cl > MAX_CODE_LENGTH) {
                throw new IllegalArgumentException("Invalid Huffman code length " + cl + " for symbol " + sym);
            }
            if (codeLengths[sym] != 0) {
                throw new IllegalArgumentException("Duplicate symbol in Huffman table: " + sym);
            }
            codeLengths[sym] = cl;
            if (cl > maxLen) {
                maxLen = cl;
            }
        }

        // Build canonical decoding tables
        int[] countByLen = new int[maxLen + 1];
        for (int s = 0; s < ALPHABET_SIZE; s++) {
            if (codeLengths[s] > 0) {
                countByLen[codeLengths[s]]++;
            }
        }

        int[] firstSymbol = new int[maxLen + 1];
        long[] firstCode = new long[maxLen + 1];
        int[] sortedSymbols = new int[symbolCount];

        int symOffset = 0;
        long code = 0L;
        for (int len = 1; len <= maxLen; len++) {
            firstSymbol[len] = symOffset;
            firstCode[len] = code;
            symOffset += countByLen[len];
            code = (code + countByLen[len]) << 1;
            if (code > (1L << (len + 1))) {
                throw new IllegalArgumentException("Over-subscribed Canonical Huffman code-length table");
            }
        }

        int[] nextIdx = Arrays.copyOf(firstSymbol, maxLen + 1);
        for (int s = 0; s < ALPHABET_SIZE; s++) {
            int cl = codeLengths[s];
            if (cl > 0) {
                sortedSymbols[nextIdx[cl]++] = s;
            }
        }

        byte[] out = new byte[originalLen];
        int bytePos = pos;
        int bitPos = 0; // 0..7 within current byte (MSB-first)

        for (int i = 0; i < originalLen; i++) {
            long curCode = 0L;
            boolean decoded = false;
            for (int len = 1; len <= maxLen; len++) {
                if (bytePos >= compressed.length) {
                    throw new IllegalArgumentException("Truncated Huffman bitstream at output index " + i);
                }
                int bit = (compressed[bytePos] >>> (7 - bitPos)) & 1;
                bitPos++;
                if (bitPos == 8) {
                    bitPos = 0;
                    bytePos++;
                }
                curCode = (curCode << 1) | bit;
                long diff = curCode - firstCode[len];
                if (diff >= 0 && diff < countByLen[len]) {
                    out[i] = (byte) sortedSymbols[firstSymbol[len] + (int) diff];
                    decoded = true;
                    break;
                }
            }
            if (!decoded) {
                throw new IllegalArgumentException("Invalid Huffman code sequence at output index " + i);
            }
        }

        return out;
    }

    private static long[] buildCanonicalCodes(int[] codeLengths) {
        int maxLen = 0;
        for (int cl : codeLengths) {
            if (cl > maxLen) {
                maxLen = cl;
            }
        }
        int[] countByLen = new int[maxLen + 1];
        for (int cl : codeLengths) {
            if (cl > 0) {
                countByLen[cl]++;
            }
        }

        long[] nextCode = new long[maxLen + 1];
        long code = 0L;
        for (int len = 1; len <= maxLen; len++) {
            code = (code + countByLen[len - 1]) << 1;
            nextCode[len] = code;
        }

        long[] canonical = new long[ALPHABET_SIZE];
        for (int s = 0; s < ALPHABET_SIZE; s++) {
            int cl = codeLengths[s];
            if (cl > 0) {
                canonical[s] = nextCode[cl]++;
            }
        }
        return canonical;
    }

    private static void assignDepths(Node node, int depth, int[] codeLengths) {
        if (node.isLeaf()) {
            if (depth > MAX_CODE_LENGTH) {
                throw new IllegalStateException("Huffman tree depth exceeded " + MAX_CODE_LENGTH);
            }
            codeLengths[node.symbol] = depth;
            return;
        }
        assignDepths(node.left, depth + 1, codeLengths);
        assignDepths(node.right, depth + 1, codeLengths);
    }

    private static final class Node implements Comparable<Node> {
        final int symbol;
        final long freq;
        final int id;
        final Node left;
        final Node right;

        Node(int symbol, long freq, int id, Node left, Node right) {
            this.symbol = symbol;
            this.freq = freq;
            this.id = id;
            this.left = left;
            this.right = right;
        }

        boolean isLeaf() {
            return left == null && right == null;
        }

        @Override
        public int compareTo(Node other) {
            int cmp = Long.compare(this.freq, other.freq);
            return cmp != 0 ? cmp : Integer.compare(this.id, other.id);
        }
    }
}
