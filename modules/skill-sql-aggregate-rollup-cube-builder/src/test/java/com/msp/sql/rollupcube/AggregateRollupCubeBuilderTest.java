package com.msp.sql.rollupcube;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class AggregateRollupCubeBuilderTest {

    @Test
    void buildsRollupAndCubeClauses() {
        assertEquals("GROUP BY ROLLUP (region, category)",
                AggregateRollupCubeBuilder.rollup(List.of("region", "category")));
        assertEquals("GROUP BY CUBE (year, quarter)",
                AggregateRollupCubeBuilder.cube(List.of("year", "quarter")));
    }

    @Test
    void buildsGroupingSetsIncludingGrandTotal() {
        String sql = AggregateRollupCubeBuilder.groupingSets(
                List.of(List.of("region", "channel"), List.of("region"), List.of()));
        assertEquals("GROUP BY GROUPING SETS ((region, channel), (region), ())", sql);
    }

    @Test
    void rejectsEmptyOrInjectedIdentifiers() {
        assertThrows(IllegalArgumentException.class, () -> AggregateRollupCubeBuilder.rollup(List.of()));
        assertThrows(IllegalArgumentException.class, () -> AggregateRollupCubeBuilder.cube(List.of("a; DROP TABLE t")));
    }
}
