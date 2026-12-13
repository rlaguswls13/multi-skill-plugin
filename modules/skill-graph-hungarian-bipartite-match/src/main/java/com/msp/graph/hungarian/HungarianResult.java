package com.msp.graph.hungarian;

import java.util.Arrays;
import java.util.List;
import java.util.Objects;

/**
 * Immutable result of {@link HungarianAlgorithm}.
 *
 * <p>For rectangular matrices, {@code min(rows, cols)} assignments are produced;
 * unassigned rows or columns have value {@code -1} in {@link #rowToCol()} or {@link #colToRow()}.
 */
public final class HungarianResult {

    private final int[] rowToCol;
    private final int[] colToRow;
    private final double totalValue;
    private final HungarianMode mode;
    private final List<AssignmentPair> assignments;

    public HungarianResult(
            int[] rowToCol,
            int[] colToRow,
            double totalValue,
            HungarianMode mode,
            List<AssignmentPair> assignments
    ) {
        Objects.requireNonNull(rowToCol, "rowToCol must not be null");
        Objects.requireNonNull(colToRow, "colToRow must not be null");
        Objects.requireNonNull(mode, "mode must not be null");
        Objects.requireNonNull(assignments, "assignments must not be null");
        this.rowToCol = rowToCol.clone();
        this.colToRow = colToRow.clone();
        this.totalValue = totalValue;
        this.mode = mode;
        this.assignments = List.copyOf(assignments);
    }

    /**
     * Returns a defensive copy of the row-to-column assignment array ({@code -1} if a row is unassigned).
     */
    public int[] rowToCol() {
        return rowToCol.clone();
    }

    /**
     * Returns a defensive copy of the column-to-row assignment array ({@code -1} if a column is unassigned).
     */
    public int[] colToRow() {
        return colToRow.clone();
    }

    /**
     * Returns the optimal total cost (for {@link HungarianMode#MINIMIZE}) or total profit (for {@link HungarianMode#MAXIMIZE}).
     */
    public double totalValue() {
        return totalValue;
    }

    public HungarianMode mode() {
        return mode;
    }

    public List<AssignmentPair> assignments() {
        return assignments;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) {
            return true;
        }
        if (!(o instanceof HungarianResult that)) {
            return false;
        }
        return Double.compare(that.totalValue, totalValue) == 0
                && Arrays.equals(rowToCol, that.rowToCol)
                && Arrays.equals(colToRow, that.colToRow)
                && mode == that.mode
                && assignments.equals(that.assignments);
    }

    @Override
    public int hashCode() {
        int result = Objects.hash(totalValue, mode, assignments);
        result = 31 * result + Arrays.hashCode(rowToCol);
        result = 31 * result + Arrays.hashCode(colToRow);
        return result;
    }

    @Override
    public String toString() {
        return "HungarianResult{"
                + "mode=" + mode
                + ", totalValue=" + totalValue
                + ", rowToCol=" + Arrays.toString(rowToCol)
                + '}';
    }
}
