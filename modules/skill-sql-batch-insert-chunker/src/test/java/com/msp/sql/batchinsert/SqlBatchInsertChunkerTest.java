package com.msp.sql.batchinsert;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class SqlBatchInsertChunkerTest {

    @Test
    void splitsRowsByMaxBatchSize() {
        List<String> cols = List.of("id", "name");
        List<List<Object>> rows = List.of(
                List.of(1, "Alice"),
                List.of(2, "Bob"),
                List.of(3, "Charlie"),
                List.of(4, "Diana"),
                List.of(5, "Eve")
        );

        List<InsertChunk> chunks = SqlBatchInsertChunker.chunk("public.users", cols, rows, 2, 100);
        assertEquals(3, chunks.size());

        assertEquals(0, chunks.get(0).chunkIndex());
        assertEquals("INSERT INTO public.users (id, name) VALUES (?, ?), (?, ?)", chunks.get(0).sql());
        assertEquals(List.of(1, "Alice", 2, "Bob"), chunks.get(0).parameters());
        assertEquals(2, chunks.get(0).rowCount());
        assertEquals(4, chunks.get(0).parameterCount());

        assertEquals(2, chunks.get(2).chunkIndex());
        assertEquals("INSERT INTO public.users (id, name) VALUES (?, ?)", chunks.get(2).sql());
        assertEquals(List.of(5, "Eve"), chunks.get(2).parameters());
        assertEquals(1, chunks.get(2).rowCount());
    }

    @Test
    void respectsMaxBindParameterLimitOverBatchSize() {
        // 5 columns, maxBatchSize = 1000, MSSQL maxBindParams = 2100 -> max 420 rows per chunk
        List<String> cols = List.of("c1", "c2", "c3", "c4", "c5");
        List<List<Object>> rows = new ArrayList<>();
        for (int i = 0; i < 900; i++) {
            rows.add(List.of(i, i + 1, i + 2, i + 3, i + 4));
        }

        List<InsertChunk> chunks = SqlBatchInsertChunker.chunk(
                "events", cols, rows, 1000, SqlBatchInsertChunker.MAX_BIND_PARAMS_MSSQL);

        assertEquals(3, chunks.size());
        assertEquals(420, chunks.get(0).rowCount());
        assertEquals(2100, chunks.get(0).parameterCount());
        assertEquals(420, chunks.get(1).rowCount());
        assertEquals(60, chunks.get(2).rowCount());
        assertEquals(300, chunks.get(2).parameterCount());
    }

    @Test
    void preservesNullBindValuesAndSupportsMapInput() {
        List<String> cols = List.of("id", "nickname", "email");
        List<List<Object>> rows = List.of(
                Arrays.asList(10L, null, "a@example.com")
        );

        List<InsertChunk> chunks = SqlBatchInsertChunker.chunk("members", cols, rows);
        assertEquals(1, chunks.size());
        assertNull(chunks.get(0).parameters().get(1));

        List<InsertChunk> mapChunks = SqlBatchInsertChunker.chunkMaps(
                "members",
                cols,
                List.of(Map.of("id", 10L, "email", "a@example.com")),
                100,
                1000
        );
        assertEquals(1, mapChunks.size());
        assertEquals(10L, mapChunks.get(0).parameters().get(0));
        assertNull(mapChunks.get(0).parameters().get(1));
        assertEquals("a@example.com", mapChunks.get(0).parameters().get(2));
    }

    @Test
    void returnsEmptyListWhenRowsEmpty() {
        List<InsertChunk> chunks = SqlBatchInsertChunker.chunk("logs", List.of("id", "msg"), List.of(), 100, 1000);
        assertTrue(chunks.isEmpty());
    }

    @Test
    void rejectsSqlInjectionIdentifiersAndInvalidInputs() {
        List<List<Object>> singleRow = List.of(List.of(1));

        assertThrows(IllegalArgumentException.class,
                () -> SqlBatchInsertChunker.chunk("users; DROP TABLE users--", List.of("id"), singleRow));
        assertThrows(IllegalArgumentException.class,
                () -> SqlBatchInsertChunker.chunk("users", List.of("id; --"), singleRow));
        assertThrows(IllegalArgumentException.class,
                () -> SqlBatchInsertChunker.chunk("users", List.of("id", "id"), List.of(List.of(1, 2))));
        assertThrows(IllegalArgumentException.class,
                () -> SqlBatchInsertChunker.chunk("users", List.of("id", "name"), singleRow));
        assertThrows(IllegalArgumentException.class,
                () -> SqlBatchInsertChunker.chunk("users", List.of("id", "name", "email"),
                        List.of(List.of(1, "a", "b")), 10, 2));
    }
}
