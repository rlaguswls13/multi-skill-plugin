package com.msp.bin.reedsolomon;

import java.util.Arrays;

/**
 * GF(2^8) Reed-Solomon erasure codec (primitive polynomial {@code 0x11D}) supporting systematic
 * parity shard generation and reconstruction of any {@code k} surviving shards out of {@code k + m}.
 */
public final class ReedSolomonGf256Codec {

    private static final int[] EXP = new int[512];
    private static final int[] LOG = new int[256];

    static {
        int x = 1;
        for (int i = 0; i < 255; i++) {
            EXP[i] = x;
            LOG[x] = i;
            x <<= 1;
            if ((x & 0x100) != 0) {
                x ^= 0x11D;
            }
        }
        for (int i = 255; i < 512; i++) {
            EXP[i] = EXP[i - 255];
        }
    }

    private final int dataShards;
    private final int parityShards;
    private final int totalShards;
    private final int[][] encMatrix;

    public ReedSolomonGf256Codec(int dataShards, int parityShards) {
        if (dataShards <= 0 || parityShards <= 0 || dataShards + parityShards > 255) {
            throw new IllegalArgumentException("Invalid shard counts");
        }
        this.dataShards = dataShards;
        this.parityShards = parityShards;
        this.totalShards = dataShards + parityShards;
        this.encMatrix = buildSystematicMatrix(dataShards, totalShards);
    }

    public byte[][] encode(byte[][] data) {
        if (data == null || data.length != dataShards) {
            throw new IllegalArgumentException("Expected " + dataShards + " data shards");
        }
        int shardLen = data[0].length;
        byte[][] out = new byte[totalShards][shardLen];
        for (int i = 0; i < dataShards; i++) {
            if (data[i].length != shardLen) {
                throw new IllegalArgumentException("All shards must have identical length");
            }
            out[i] = Arrays.copyOf(data[i], shardLen);
        }
        for (int p = 0; p < parityShards; p++) {
            int row = dataShards + p;
            for (int col = 0; col < dataShards; col++) {
                int coeff = encMatrix[row][col];
                for (int b = 0; b < shardLen; b++) {
                    out[row][b] ^= (byte) mul(coeff, data[col][b] & 0xFF);
                }
            }
        }
        return out;
    }

    public byte[][] reconstructData(byte[][] shards, boolean[] present) {
        if (shards.length != totalShards || present.length != totalShards) {
            throw new IllegalArgumentException("Invalid shards/present array length");
        }
        int[] selectedRows = new int[dataShards];
        int found = 0;
        int shardLen = -1;
        for (int i = 0; i < totalShards && found < dataShards; i++) {
            if (present[i]) {
                selectedRows[found++] = i;
                shardLen = shards[i].length;
            }
        }
        if (found < dataShards) {
            throw new IllegalArgumentException("Not enough shards present to reconstruct");
        }
        int[][] sub = new int[dataShards][dataShards];
        for (int r = 0; r < dataShards; r++) {
            System.arraycopy(encMatrix[selectedRows[r]], 0, sub[r], 0, dataShards);
        }
        int[][] inv = invert(sub);
        byte[][] recovered = new byte[dataShards][shardLen];
        for (int r = 0; r < dataShards; r++) {
            for (int c = 0; c < dataShards; c++) {
                int coeff = inv[r][c];
                byte[] src = shards[selectedRows[c]];
                for (int b = 0; b < shardLen; b++) {
                    recovered[r][b] ^= (byte) mul(coeff, src[b] & 0xFF);
                }
            }
        }
        return recovered;
    }

    private static int[][] buildSystematicMatrix(int k, int n) {
        int[][] vand = new int[n][k];
        for (int r = 0; r < n; r++) {
            for (int c = 0; c < k; c++) {
                vand[r][c] = pow(r, c);
            }
        }
        int[][] top = new int[k][k];
        for (int r = 0; r < k; r++) {
            System.arraycopy(vand[r], 0, top[r], 0, k);
        }
        int[][] topInv = invert(top);
        return matMul(vand, topInv);
    }

    private static int[][] matMul(int[][] a, int[][] b) {
        int rows = a.length;
        int cols = b[0].length;
        int inner = b.length;
        int[][] res = new int[rows][cols];
        for (int r = 0; r < rows; r++) {
            for (int c = 0; c < cols; c++) {
                int sum = 0;
                for (int i = 0; i < inner; i++) {
                    sum ^= mul(a[r][i], b[i][c]);
                }
                res[r][c] = sum;
            }
        }
        return res;
    }

    private static int[][] invert(int[][] m) {
        int n = m.length;
        int[][] aug = new int[n][2 * n];
        for (int r = 0; r < n; r++) {
            System.arraycopy(m[r], 0, aug[r], 0, n);
            aug[r][n + r] = 1;
        }
        for (int col = 0; col < n; col++) {
            int pivot = col;
            while (pivot < n && aug[pivot][col] == 0) {
                pivot++;
            }
            if (pivot == n) {
                throw new IllegalStateException("Singular GF(256) matrix");
            }
            if (pivot != col) {
                int[] tmp = aug[col];
                aug[col] = aug[pivot];
                aug[pivot] = tmp;
            }
            int invPivot = inv(aug[col][col]);
            for (int j = 0; j < 2 * n; j++) {
                aug[col][j] = mul(aug[col][j], invPivot);
            }
            for (int r = 0; r < n; r++) {
                if (r != col && aug[r][col] != 0) {
                    int factor = aug[r][col];
                    for (int j = 0; j < 2 * n; j++) {
                        aug[r][j] ^= mul(factor, aug[col][j]);
                    }
                }
            }
        }
        int[][] invMat = new int[n][n];
        for (int r = 0; r < n; r++) {
            System.arraycopy(aug[r], n, invMat[r], 0, n);
        }
        return invMat;
    }

    static int mul(int a, int b) {
        if (a == 0 || b == 0) return 0;
        return EXP[LOG[a] + LOG[b]];
    }

    static int inv(int a) {
        if (a == 0) throw new ArithmeticException("Division by zero in GF(256)");
        return EXP[255 - LOG[a]];
    }

    static int pow(int base, int exp) {
        if (exp == 0) return 1;
        if (base == 0) return 0;
        return EXP[(LOG[base] * exp) % 255];
    }
}
