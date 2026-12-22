package com.msp.bin.qrcode;

import java.nio.charset.StandardCharsets;
import java.util.Objects;

/**
 * Pure Java QR Code (Version 1–4, Byte Mode, EC Level L) matrix generator with finder patterns,
 * timing patterns, Reed-Solomon EC codewords, data zig-zag placement, mask 0, and SVG/ASCII export.
 */
public final class QrCodeMatrixGenerator {

    private static final int[] DATA_CODEWORDS_L = {0, 19, 34, 55, 80};
    private static final int[] EC_CODEWORDS_L = {0, 7, 10, 15, 20};
    private static final int[] ALIGN_POS = {0, 0, 18, 22, 26};
    // Format info for EC Level L (01) + Mask 0 (000) -> 0x77C4 (15 bits)
    private static final int FORMAT_L_MASK0 = 0x77C4;

    public record QrMatrix(int version, int size, boolean[][] modules) {
        public String toAscii() {
            StringBuilder sb = new StringBuilder();
            for (int r = 0; r < size; r++) {
                for (int c = 0; c < size; c++) {
                    sb.append(modules[r][c] ? "##" : "  ");
                }
                sb.append('\n');
            }
            return sb.toString();
        }

        public String toSvg(int scale, int quietZone) {
            int dim = (size + quietZone * 2) * scale;
            StringBuilder sb = new StringBuilder();
            sb.append("<svg xmlns=\"http://www.w3.org/2000/svg\" viewBox=\"0 0 ").append(dim).append(' ').append(dim).append("\">");
            sb.append("<rect width=\"100%\" height=\"100%\" fill=\"#fff\"/>");
            for (int r = 0; r < size; r++) {
                for (int c = 0; c < size; c++) {
                    if (modules[r][c]) {
                        sb.append("<rect x=\"").append((c + quietZone) * scale)
                                .append("\" y=\"").append((r + quietZone) * scale)
                                .append("\" width=\"").append(scale)
                                .append("\" height=\"").append(scale).append("\" fill=\"#000\"/>");
                    }
                }
            }
            sb.append("</svg>");
            return sb.toString();
        }
    }

    private QrCodeMatrixGenerator() {}

    public static QrMatrix generate(String content) {
        Objects.requireNonNull(content, "content cannot be null");
        byte[] bytes = content.getBytes(StandardCharsets.UTF_8);
        int version = selectVersion(bytes.length);
        int size = 17 + 4 * version;

        byte[] dataCw = encodeDataCodewords(bytes, DATA_CODEWORDS_L[version]);
        byte[] ecCw = computeReedSolomon(dataCw, EC_CODEWORDS_L[version]);
        byte[] full = new byte[dataCw.length + ecCw.length];
        System.arraycopy(dataCw, 0, full, 0, dataCw.length);
        System.arraycopy(ecCw, 0, full, dataCw.length, ecCw.length);

        boolean[][] modules = new boolean[size][size];
        boolean[][] isFunction = new boolean[size][size];

        drawFinder(modules, isFunction, 0, 0);
        drawFinder(modules, isFunction, size - 7, 0);
        drawFinder(modules, isFunction, 0, size - 7);
        if (ALIGN_POS[version] > 0) {
            drawAlignment(modules, isFunction, ALIGN_POS[version], ALIGN_POS[version]);
        }
        drawTiming(modules, isFunction, size);
        drawFormat(modules, isFunction, size);

        placeDataAndMask0(modules, isFunction, size, full);
        return new QrMatrix(version, size, modules);
    }

    private static int selectVersion(int byteLen) {
        for (int v = 1; v <= 4; v++) {
            if (byteLen <= DATA_CODEWORDS_L[v] - 2) {
                return v;
            }
        }
        throw new IllegalArgumentException("Payload too large for QR Version 1-4 (max 78 bytes): " + byteLen);
    }

    private static byte[] encodeDataCodewords(byte[] payload, int capacity) {
        int[] bits = new int[capacity * 8];
        int pos = 0;
        // Byte mode indicator 0100
        pos = putBits(bits, pos, 0b0100, 4);
        pos = putBits(bits, pos, payload.length, 8);
        for (byte b : payload) {
            pos = putBits(bits, pos, b & 0xFF, 8);
        }
        int term = Math.min(4, capacity * 8 - pos);
        pos += term;
        while (pos % 8 != 0) pos++;
        byte[] cw = new byte[capacity];
        int cwCount = pos / 8;
        for (int i = 0; i < cwCount; i++) {
            int val = 0;
            for (int b = 0; b < 8; b++) val = (val << 1) | bits[i * 8 + b];
            cw[i] = (byte) val;
        }
        byte[] pad = {(byte) 0xEC, (byte) 0x11};
        for (int i = cwCount; i < capacity; i++) {
            cw[i] = pad[(i - cwCount) % 2];
        }
        return cw;
    }

    private static int putBits(int[] bits, int pos, int val, int count) {
        for (int i = count - 1; i >= 0; i--) {
            bits[pos++] = (val >>> i) & 1;
        }
        return pos;
    }

    private static byte[] computeReedSolomon(byte[] data, int degree) {
        int[] gen = new int[degree + 1];
        gen[0] = 1;
        int root = 1;
        for (int i = 0; i < degree; i++) {
            for (int j = i + 1; j > 0; j--) {
                gen[j] = gen[j - 1] ^ gfMul(gen[j], root);
            }
            gen[0] = gfMul(gen[0], root);
            root = gfMul(root, 2);
        }
        int[] rem = new int[degree];
        for (byte b : data) {
            int factor = (b & 0xFF) ^ rem[0];
            System.arraycopy(rem, 1, rem, 0, degree - 1);
            rem[degree - 1] = 0;
            for (int j = 0; j < degree; j++) {
                rem[j] ^= gfMul(gen[degree - 1 - j], factor);
            }
        }
        byte[] out = new byte[degree];
        for (int i = 0; i < degree; i++) out[i] = (byte) rem[i];
        return out;
    }

    private static int gfMul(int x, int y) {
        int z = 0;
        for (int i = 7; i >= 0; i--) {
            z = (z << 1) ^ ((z >>> 7) * 0x11D);
            z ^= ((y >>> i) & 1) * x;
        }
        return z;
    }

    private static void drawFinder(boolean[][] m, boolean[][] f, int row, int col) {
        for (int r = -1; r <= 7; r++) {
            for (int c = -1; c <= 7; c++) {
                int rr = row + r, cc = col + c;
                if (rr < 0 || rr >= m.length || cc < 0 || cc >= m.length) continue;
                int dist = Math.max(Math.abs(r - 3), Math.abs(c - 3));
                m[rr][cc] = (dist != 2 && dist != 4);
                f[rr][cc] = true;
            }
        }
    }

    private static void drawAlignment(boolean[][] m, boolean[][] f, int cr, int cc) {
        for (int r = -2; r <= 2; r++) {
            for (int c = -2; c <= 2; c++) {
                int dist = Math.max(Math.abs(r), Math.abs(c));
                m[cr + r][cc + c] = (dist != 1);
                f[cr + r][cc + c] = true;
            }
        }
    }

    private static void drawTiming(boolean[][] m, boolean[][] f, int size) {
        for (int i = 8; i < size - 8; i++) {
            m[6][i] = (i % 2 == 0);
            f[6][i] = true;
            m[i][6] = (i % 2 == 0);
            f[i][6] = true;
        }
        m[size - 8][8] = true;
        f[size - 8][8] = true;
    }

    private static void drawFormat(boolean[][] m, boolean[][] f, int size) {
        for (int i = 0; i <= 5; i++) setFmt(m, f, 8, i, i);
        setFmt(m, f, 8, 7, 6);
        setFmt(m, f, 8, 8, 7);
        setFmt(m, f, 7, 8, 8);
        for (int i = 9; i < 15; i++) setFmt(m, f, 14 - i, 8, i);
        for (int i = 0; i < 8; i++) setFmt(m, f, size - 1 - i, 8, i);
        for (int i = 8; i < 15; i++) setFmt(m, f, 8, size - 15 + i, i);
    }

    private static void setFmt(boolean[][] m, boolean[][] f, int r, int c, int bitIdx) {
        m[r][c] = ((FORMAT_L_MASK0 >>> bitIdx) & 1) != 0;
        f[r][c] = true;
    }

    private static void placeDataAndMask0(boolean[][] m, boolean[][] f, int size, byte[] data) {
        int bitIdx = 0;
        int totalBits = data.length * 8;
        boolean upward = true;
        for (int right = size - 1; right >= 1; right -= 2) {
            if (right == 6) right = 5;
            for (int v = 0; v < size; v++) {
                int r = upward ? (size - 1 - v) : v;
                for (int dx = 0; dx < 2; dx++) {
                    int c = right - dx;
                    if (!f[r][c]) {
                        boolean bit = false;
                        if (bitIdx < totalBits) {
                            bit = ((data[bitIdx >>> 3] >>> (7 - (bitIdx & 7))) & 1) != 0;
                            bitIdx++;
                        }
                        boolean mask = ((r + c) % 2 == 0);
                        m[r][c] = bit ^ mask;
                    }
                }
            }
            upward = !upward;
        }
    }
}
