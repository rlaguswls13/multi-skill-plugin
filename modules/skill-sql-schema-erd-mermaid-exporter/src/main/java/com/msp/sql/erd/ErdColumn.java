package com.msp.sql.erd;

import java.util.Collections;
import java.util.EnumSet;
import java.util.Set;

/**
 * Immutable column descriptor for Mermaid {@code erDiagram} generation.
 */
public final class ErdColumn {

    private final String name;
    private final String dataType;
    private final Set<KeyMarker> markers;
    private final String comment;

    public ErdColumn(String name, String dataType, Set<KeyMarker> markers, String comment) {
        if (name == null || name.isBlank()) {
            throw new IllegalArgumentException("Column name must not be blank");
        }
        if (dataType == null || dataType.isBlank()) {
            throw new IllegalArgumentException("Column dataType must not be blank: " + name);
        }
        this.name = name.trim();
        this.dataType = dataType.trim();
        EnumSet<KeyMarker> ordered = EnumSet.noneOf(KeyMarker.class);
        if (markers != null) {
            ordered.addAll(markers);
        }
        this.markers = Collections.unmodifiableSet(ordered);
        this.comment = (comment == null || comment.isBlank()) ? null : comment.trim();
    }

    public static ErdColumn of(String name, String dataType) {
        return new ErdColumn(name, dataType, Set.of(), null);
    }

    public static ErdColumn of(String name, String dataType, String comment) {
        return new ErdColumn(name, dataType, Set.of(), comment);
    }

    public static ErdColumn pk(String name, String dataType) {
        return new ErdColumn(name, dataType, Set.of(KeyMarker.PK), null);
    }

    public static ErdColumn fk(String name, String dataType) {
        return new ErdColumn(name, dataType, Set.of(KeyMarker.FK), null);
    }

    public static ErdColumn fk(String name, String dataType, String comment) {
        return new ErdColumn(name, dataType, Set.of(KeyMarker.FK), comment);
    }

    public static ErdColumn uk(String name, String dataType) {
        return new ErdColumn(name, dataType, Set.of(KeyMarker.UK), null);
    }

    public static ErdColumn pkFk(String name, String dataType) {
        return new ErdColumn(name, dataType, Set.of(KeyMarker.PK, KeyMarker.FK), null);
    }

    public String name() {
        return name;
    }

    public String dataType() {
        return dataType;
    }

    public Set<KeyMarker> markers() {
        return markers;
    }

    public String comment() {
        return comment;
    }
}
