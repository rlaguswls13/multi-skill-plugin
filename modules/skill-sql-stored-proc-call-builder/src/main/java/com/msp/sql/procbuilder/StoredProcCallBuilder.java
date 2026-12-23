package com.msp.sql.procbuilder;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/**
 * Pure Java 21 JDBC stored procedure escape call syntax and IN/OUT/INOUT binding plan builder.
 */
public final class StoredProcCallBuilder {

    public enum Direction { IN, OUT, INOUT }

    public record ParamBinding(int oneBasedIndex, String name, Direction direction, String sqlTypeName, Object value) {
    }

    public record CallPlan(String jdbcEscapeSql, List<ParamBinding> bindings) {
        public List<ParamBinding> outParameters() {
            return bindings.stream().filter(b -> b.direction() != Direction.IN).toList();
        }
    }

    private final String qualifiedName;
    private final boolean hasReturnValue;
    private final List<ParamBinding> params = new ArrayList<>();

    public StoredProcCallBuilder(String qualifiedName, boolean hasReturnValue) {
        Objects.requireNonNull(qualifiedName, "qualifiedName must not be null");
        if (!qualifiedName.matches("[A-Za-z_][A-Za-z0-9_]*(\\.[A-Za-z_][A-Za-z0-9_]*)*")) {
            throw new IllegalArgumentException("Unsafe procedure name: " + qualifiedName);
        }
        this.qualifiedName = qualifiedName;
        this.hasReturnValue = hasReturnValue;
    }

    public StoredProcCallBuilder in(String name, String sqlTypeName, Object value) {
        params.add(new ParamBinding(params.size() + 1, name, Direction.IN, sqlTypeName, value));
        return this;
    }

    public StoredProcCallBuilder out(String name, String sqlTypeName) {
        params.add(new ParamBinding(params.size() + 1, name, Direction.OUT, sqlTypeName, null));
        return this;
    }

    public StoredProcCallBuilder inOut(String name, String sqlTypeName, Object value) {
        params.add(new ParamBinding(params.size() + 1, name, Direction.INOUT, sqlTypeName, value));
        return this;
    }

    public CallPlan build() {
        String placeholders = String.join(", ", params.stream().map(p -> "?").toList());
        String sql = (hasReturnValue ? "{? = call " : "{call ")
                + qualifiedName + "(" + placeholders + ")}";
        return new CallPlan(sql, List.copyOf(params));
    }
}
