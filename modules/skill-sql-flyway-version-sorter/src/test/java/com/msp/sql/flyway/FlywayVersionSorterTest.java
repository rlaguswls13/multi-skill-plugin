package com.msp.sql.flyway;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class FlywayVersionSorterTest {

    @Test
    void sortsSemanticAndUnderscoreVersionsNumericallyNotLexicographically() {
        List<String> files = List.of(
                "V1_10__add_audit_columns.sql",
                "V1_2__create_orders.sql",
                "V2__add_indexes.sql",
                "V1__init_schema.sql",
                "db/migration/V1.2.1__hotfix_orders.sql"
        );

        List<MigrationFile> sorted = FlywayVersionSorter.sort(files);

        assertEquals(List.of(
                "V1__init_schema.sql",
                "V1_2__create_orders.sql",
                "V1.2.1__hotfix_orders.sql",
                "V1_10__add_audit_columns.sql",
                "V2__add_indexes.sql"
        ), sorted.stream().map(MigrationFile::fileName).toList());
        assertEquals("1.2", sorted.get(1).version().normalized());
        assertEquals("create orders", sorted.get(1).description());
    }

    @Test
    void ordersVersionedThenRepeatableThenUndoDescending() {
        List<String> files = List.of(
                "R__refresh_materialized_views.sql",
                "U1__drop_users.sql",
                "V2__add_orders.sql",
                "R__create_reporting_views.sql",
                "U2__drop_orders.sql",
                "V1__create_users.sql"
        );

        List<MigrationFile> sorted = FlywayVersionSorter.sort(files);

        assertEquals(List.of(
                "V1__create_users.sql",
                "V2__add_orders.sql",
                "R__create_reporting_views.sql",
                "R__refresh_materialized_views.sql",
                "U2__drop_orders.sql",
                "U1__drop_users.sql"
        ), sorted.stream().map(MigrationFile::fileName).toList());
    }

    @Test
    void detectsDuplicateVersionsAndOrphanUndoScripts() {
        List<String> files = List.of(
                "V1_0__init.sql",
                "V1__duplicate_init.sql",
                "V2__orders.sql",
                "U3__orphan_undo.sql"
        );

        MigrationValidationReport report = FlywayVersionSorter.validate(files);

        assertFalse(report.isValid());
        assertTrue(report.issues().stream().anyMatch(i -> i.type() == ValidationIssueType.DUPLICATE_VERSION));
        assertTrue(report.issues().stream().anyMatch(i -> i.type() == ValidationIssueType.ORPHAN_UNDO));
    }

    @Test
    void detectsSequentialVersionGapsAndAllowsTimestampVersionsWithoutFalseGap() {
        MigrationValidationReport gapReport = FlywayVersionSorter.validate(List.of(
                "V1__init.sql",
                "V2__users.sql",
                "V4__payments.sql"
        ));
        assertFalse(gapReport.isValid());
        assertEquals(1, gapReport.issues().size());
        assertEquals(ValidationIssueType.VERSION_GAP, gapReport.issues().get(0).type());

        // Timestamp-based versions (> 100_000) should NOT trigger false sequential gap warnings
        MigrationValidationReport timestampReport = FlywayVersionSorter.validate(List.of(
                "V20260408090000__init.sql",
                "V20260409153000__add_billing.sql"
        ));
        assertTrue(timestampReport.isValid());
        assertEquals(2, timestampReport.versionedFiles().size());
    }

    @Test
    void rejectsInvalidFilenamesInParseAndReportsThemInValidate() {
        assertThrows(IllegalArgumentException.class, () -> FlywayVersionSorter.parse("V1_missing_double_underscore.sql"));
        assertThrows(IllegalArgumentException.class, () -> FlywayVersionSorter.parse("X1__wrong_prefix.sql"));
        assertThrows(IllegalArgumentException.class, () -> FlywayVersionSorter.parse("V1__bad_ext.txt"));

        MigrationValidationReport report = FlywayVersionSorter.validate(List.of(
                "V1__valid.sql",
                "bad_script.sql",
                "R__views.sql",
                "R__VIEWS.sql"
        ));
        assertFalse(report.isValid());
        assertTrue(report.issues().stream().anyMatch(i -> i.type() == ValidationIssueType.INVALID_FILENAME));
        assertTrue(report.issues().stream().anyMatch(i -> i.type() == ValidationIssueType.DUPLICATE_REPEATABLE_DESCRIPTION));
    }
}
