package com.msp.sql.procbuilder;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class StoredProcCallBuilderTest {

    @Test
    void buildsProcedureCallWithInAndOutParams() {
        var plan = new StoredProcCallBuilder("billing.close_month", false)
                .in("p_month", "VARCHAR", "2026-12")
                .out("p_count", "INTEGER")
                .inOut("p_status", "VARCHAR", "PENDING")
                .build();
        assertEquals("{call billing.close_month(?, ?, ?)}", plan.jdbcEscapeSql());
        assertEquals(3, plan.bindings().size());
        assertEquals(2, plan.outParameters().size());
    }

    @Test
    void buildsFunctionCallWithReturnValue() {
        var plan = new StoredProcCallBuilder("fn_tax_rate", true)
                .in("country", "VARCHAR", "KR")
                .build();
        assertEquals("{? = call fn_tax_rate(?)}", plan.jdbcEscapeSql());
    }

    @Test
    void rejectsUnsafeProcedureIdentifier() {
        assertThrows(IllegalArgumentException.class, () -> new StoredProcCallBuilder("sp; DROP TABLE t", false));
    }
}
