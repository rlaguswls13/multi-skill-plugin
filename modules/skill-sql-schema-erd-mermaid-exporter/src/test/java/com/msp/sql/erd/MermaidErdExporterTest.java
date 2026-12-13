package com.msp.sql.erd;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class MermaidErdExporterTest {

    @Test
    void exportsEntitiesColumnsKeyMarkersAndRelationships() {
        ErdTable users = ErdTable.builder("users")
                .column(ErdColumn.pk("id", "BIGINT"))
                .column(ErdColumn.uk("email", "VARCHAR(255)"))
                .column(ErdColumn.of("created_at", "TIMESTAMP"))
                .build();

        ErdTable orders = ErdTable.builder("orders")
                .column(ErdColumn.pk("id", "BIGINT"))
                .column(ErdColumn.fk("user_id", "BIGINT", "owner user"))
                .column(ErdColumn.of("total_amount", "DECIMAL(12, 2)"))
                .build();

        ErdSchema schema = ErdSchema.builder()
                .table(users)
                .table(orders)
                .relationship("users", "orders", Cardinality.ONE_TO_ZERO_OR_MORE, "places")
                .build();

        String mermaid = MermaidErdExporter.export(schema);

        String expected = """
                erDiagram
                    users {
                        BIGINT id PK
                        VARCHAR(255) email UK
                        TIMESTAMP created_at
                    }
                    orders {
                        BIGINT id PK
                        BIGINT user_id FK "owner user"
                        DECIMAL(12_2) total_amount
                    }
                    users ||--o{ orders : "places\"""";
        assertEquals(expected, mermaid);
    }

    @Test
    void supportsCompositePkFkMarkersAndMultipleCardinalities() {
        ErdTable roles = ErdTable.builder("roles")
                .column(ErdColumn.pk("id", "INT"))
                .build();
        ErdTable users = ErdTable.builder("users")
                .column(ErdColumn.pk("id", "BIGINT"))
                .build();
        ErdTable userRoles = ErdTable.builder("user_roles")
                .column(ErdColumn.pkFk("user_id", "BIGINT"))
                .column(ErdColumn.pkFk("role_id", "INT"))
                .build();

        ErdSchema schema = ErdSchema.builder()
                .table(users)
                .table(roles)
                .table(userRoles)
                .relationship("users", "user_roles", Cardinality.ONE_TO_MANY, "assigned")
                .relationship("roles", "user_roles", Cardinality.ONE_TO_MANY, "granted")
                .build();

        String mermaid = MermaidErdExporter.export(schema);

        assertTrue(mermaid.contains("BIGINT user_id PK,FK"));
        assertTrue(mermaid.contains("INT role_id PK,FK"));
        assertTrue(mermaid.contains("users ||--|{ user_roles : \"assigned\""));
        assertTrue(mermaid.contains("roles ||--|{ user_roles : \"granted\""));
    }

    @Test
    void sanitizesSpacesInDataTypesAndQuotesInComments() {
        ErdTable metrics = ErdTable.builder("metrics")
                .column(ErdColumn.pk("id", "BIGINT"))
                .column(ErdColumn.of("score", "DOUBLE PRECISION", "score \"normalized\""))
                .build();

        String mermaid = MermaidErdExporter.export(List.of(metrics), List.of());

        assertTrue(mermaid.contains("DOUBLE_PRECISION score \"score 'normalized'\""));
    }

    @Test
    void rejectsUnknownRelationshipEndpoints() {
        ErdTable users = ErdTable.builder("users")
                .column(ErdColumn.pk("id", "BIGINT"))
                .build();

        ErdSchema broken = ErdSchema.builder()
                .table(users)
                .relationship("users", "ghost_table", Cardinality.ONE_TO_ONE, "links")
                .build();

        assertThrows(IllegalArgumentException.class, () -> MermaidErdExporter.export(broken));
    }

    @Test
    void rejectsDuplicateTableNamesAndEmptyTables() {
        ErdTable t1 = ErdTable.builder("users").column(ErdColumn.pk("id", "BIGINT")).build();
        ErdTable t2 = ErdTable.builder("users").column(ErdColumn.pk("id", "BIGINT")).build();

        assertThrows(IllegalArgumentException.class, () -> MermaidErdExporter.export(List.of(t1, t2), List.of()));
        assertThrows(IllegalArgumentException.class, () -> MermaidErdExporter.export(List.of(), List.of()));
    }
}
