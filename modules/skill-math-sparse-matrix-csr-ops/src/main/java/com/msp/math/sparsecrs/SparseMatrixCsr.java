package com.msp.math.sparsecrs;

import java.util.Arrays;

/**
 * Pure Java Compressed Sparse Row (CSR) sparse matrix representation.
 * Supports dense-to-CSR conversion, SpMV ({@code y = A * x}), element lookup, and transpose.
 */
public final class SparseMatrixCsr {

    private final int rows;
    private final int cols;
    private final double[] values;
    private final int[] colIndices;
    private final int[] rowPointers;

    private SparseMatrixCsr(int rows, int cols, double[] values, int[] colIndices, int[] rowPointers) {
        this.rows = rows;
        this.cols = cols;
        this.values = values;
        this.colIndices = colIndices;
        this.rowPointers = rowPointers;
    }

    public static SparseMatrixCsr fromDense(double[][] dense) {
        if (dense == null || dense.length == 0 || dense[0].length == 0) {
            throw new IllegalArgumentException("dense matrix must be non-empty");
        }
        int r = dense.length;
        int c = dense[0].length;
        int nnz = 0;
        for (double[] row : dense) {
            if (row.length != c) throw new IllegalArgumentException("Ragged matrix");
            for (double v : row) if (v != 0.0) nnz++;
        }
        double[] vals = new double[nnz];
        int[] cols = new int[nnz];
        int[] rowPtr = new int[r + 1];
        int k = 0;
        for (int i = 0; i < r; i++) {
            rowPtr[i] = k;
            for (int j = 0; j < c; j++) {
                if (dense[i][j] != 0.0) {
                    vals[k] = dense[i][j];
                    cols[k] = j;
                    k++;
                }
            }
        }
        rowPtr[r] = k;
        return new SparseMatrixCsr(r, c, vals, cols, rowPtr);
    }

    public double[] multiplyVector(double[] x) {
        if (x == null || x.length != cols) {
            throw new IllegalArgumentException("Vector length must equal cols=" + cols);
        }
        double[] y = new double[rows];
        for (int i = 0; i < rows; i++) {
            double sum = 0.0;
            for (int idx = rowPointers[i]; idx < rowPointers[i + 1]; idx++) {
                sum += values[idx] * x[colIndices[idx]];
            }
            y[i] = sum;
        }
        return y;
    }

    public double get(int r, int c) {
        if (r < 0 || r >= rows || c < 0 || c >= cols) throw new IndexOutOfBoundsException();
        int idx = Arrays.binarySearch(colIndices, rowPointers[r], rowPointers[r + 1], c);
        return idx >= 0 ? values[idx] : 0.0;
    }

    public SparseMatrixCsr transpose() {
        int nnz = values.length;
        int[] tRowPtr = new int[cols + 1];
        for (int col : colIndices) tRowPtr[col + 1]++;
        for (int i = 0; i < cols; i++) tRowPtr[i + 1] += tRowPtr[i];

        double[] tVals = new double[nnz];
        int[] tCols = new int[nnz];
        int[] nextPos = tRowPtr.clone();
        for (int i = 0; i < rows; i++) {
            for (int idx = rowPointers[i]; idx < rowPointers[i + 1]; idx++) {
                int col = colIndices[idx];
                int dest = nextPos[col]++;
                tVals[dest] = values[idx];
                tCols[dest] = i;
            }
        }
        return new SparseMatrixCsr(cols, rows, tVals, tCols, tRowPtr);
    }

    public int rows() { return rows; }
    public int cols() { return cols; }
    public int nonZeroCount() { return values.length; }
}
