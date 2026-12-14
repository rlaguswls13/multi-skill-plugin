package com.msp.sql.recordmapper;

import java.lang.reflect.Constructor;
import java.lang.reflect.RecordComponent;
import java.math.BigDecimal;
import java.sql.ResultSet;
import java.sql.ResultSetMetaData;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;

/**
 * Pure Java 21 JDBC ResultSet / column-Map to Java Record mapper with snake_case <-> camelCase matching.
 */
public final class JdbcRecordMapper {

    private JdbcRecordMapper() {
    }

    public static <T extends Record> T mapRow(Map<String, ?> row, Class<T> recordType) {
        Objects.requireNonNull(row, "row");
        Objects.requireNonNull(recordType, "recordType");
        if (!recordType.isRecord()) {
            throw new IllegalArgumentException(recordType.getName() + " is not a Java record");
        }

        Map<String, Object> normalized = new LinkedHashMap<>();
        for (Map.Entry<String, ?> e : row.entrySet()) {
            if (e.getKey() != null) {
                normalized.put(normalizeKey(e.getKey()), e.getValue());
            }
        }

        RecordComponent[] components = recordType.getRecordComponents();
        Class<?>[] paramTypes = new Class<?>[components.length];
        Object[] args = new Object[components.length];
        for (int i = 0; i < components.length; i++) {
            paramTypes[i] = components[i].getType();
            Object raw = normalized.get(normalizeKey(components[i].getName()));
            args[i] = convert(raw, paramTypes[i]);
        }

        try {
            Constructor<T> ctor = recordType.getDeclaredConstructor(paramTypes);
            ctor.setAccessible(true);
            return ctor.newInstance(args);
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException("Failed to instantiate record " + recordType.getName(), e);
        }
    }

    public static <T extends Record> List<T> mapResultSet(ResultSet rs, Class<T> recordType) throws SQLException {
        Objects.requireNonNull(rs, "rs");
        ResultSetMetaData meta = rs.getMetaData();
        int cols = meta.getColumnCount();
        List<T> results = new ArrayList<>();
        while (rs.next()) {
            Map<String, Object> row = new LinkedHashMap<>();
            for (int c = 1; c <= cols; c++) {
                String label = meta.getColumnLabel(c);
                row.put(label != null && !label.isEmpty() ? label : meta.getColumnName(c), rs.getObject(c));
            }
            results.add(mapRow(row, recordType));
        }
        return results;
    }

    private static String normalizeKey(String key) {
        return key.replace("_", "").replace("-", "").toLowerCase(Locale.ROOT);
    }

    private static Object convert(Object raw, Class<?> targetType) {
        if (raw == null) {
            if (targetType.isPrimitive()) {
                if (targetType == boolean.class) return false;
                if (targetType == int.class) return 0;
                if (targetType == long.class) return 0L;
                if (targetType == double.class) return 0.0d;
                if (targetType == float.class) return 0.0f;
                if (targetType == short.class) return (short) 0;
                if (targetType == byte.class) return (byte) 0;
                if (targetType == char.class) return '\0';
            }
            return null;
        }
        if (targetType.isInstance(raw)) return raw;
        if (targetType == String.class) return String.valueOf(raw);
        if (targetType == int.class || targetType == Integer.class) {
            return raw instanceof Number n ? n.intValue() : Integer.parseInt(raw.toString());
        }
        if (targetType == long.class || targetType == Long.class) {
            return raw instanceof Number n ? n.longValue() : Long.parseLong(raw.toString());
        }
        if (targetType == double.class || targetType == Double.class) {
            return raw instanceof Number n ? n.doubleValue() : Double.parseDouble(raw.toString());
        }
        if (targetType == boolean.class || targetType == Boolean.class) {
            if (raw instanceof Boolean b) return b;
            if (raw instanceof Number n) return n.intValue() != 0;
            return Boolean.parseBoolean(raw.toString());
        }
        if (targetType == BigDecimal.class) {
            return raw instanceof BigDecimal bd ? bd : new BigDecimal(raw.toString());
        }
        if (targetType.isEnum()) {
            @SuppressWarnings({"unchecked", "rawtypes"})
            Object enumVal = Enum.valueOf((Class<? extends Enum>) targetType, raw.toString());
            return enumVal;
        }
        throw new IllegalArgumentException("Cannot convert " + raw.getClass().getName() + " to " + targetType.getName());
    }
}
