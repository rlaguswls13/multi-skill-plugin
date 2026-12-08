package com.msp.sql.batchinsert;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Objects;

/**
 * A single parameterized multi-row SQL {@code INSERT} chunk.
 *
 * @param chunkIndex zero-based index of this chunk
 * @param sql        parameterized SQL statement ({@code INSERT INTO tbl (c1, c2) VALUES (?, ?), (?, ?)})
 * @param parameters flattened bind parameter values in exact placeholder order (may contain {@code null} elements)
 * @param rowCount   number of rows included in this chunk
 */
public record InsertChunk(
        int chunkIndex,
        String sql,
        List<Object> parameters,
        int rowCount
) {
    public InsertChunk {
        if (chunkIndex < 0) {
            throw new IllegalArgumentException("chunkIndex must be >= 0");
        }
        Objects.requireNonNull(sql, "sql must not be null");
        Objects.requireNonNull(parameters, "parameters must not be null");
        if (rowCount < 1) {
            throw new IllegalArgumentException("rowCount must be >= 1");
        }
        // Preserve null bind values (List.copyOf forbids nulls)
        parameters = Collections.unmodifiableList(new ArrayList<>(parameters));
    }

    /**
     * Returns the total number of {@code ?} bind parameters in this chunk.
     */
    public int parameterCount() {
        return parameters.size();
    }
}
