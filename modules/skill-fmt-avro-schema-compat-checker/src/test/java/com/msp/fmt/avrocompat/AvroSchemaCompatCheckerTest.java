package com.msp.fmt.avrocompat;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class AvroSchemaCompatCheckerTest {

    @Test
    void allowsAddingFieldWithDefaultAndIntToLongPromotionBackward() {
        var v1 = new AvroSchemaCompatChecker.RecordSchema("Order", List.of(
                new AvroSchemaCompatChecker.Field("id", "int", false)));
        var v2 = new AvroSchemaCompatChecker.RecordSchema("Order", List.of(
                new AvroSchemaCompatChecker.Field("id", "long", false),
                new AvroSchemaCompatChecker.Field("note", "string", true)));

        assertTrue(AvroSchemaCompatChecker.check(v1, v2, AvroSchemaCompatChecker.Mode.BACKWARD).compatible());
        assertFalse(AvroSchemaCompatChecker.check(v1, v2, AvroSchemaCompatChecker.Mode.FORWARD).compatible());
    }

    @Test
    void rejectsNewRequiredFieldWithoutDefault() {
        var v1 = new AvroSchemaCompatChecker.RecordSchema("User", List.of(
                new AvroSchemaCompatChecker.Field("id", "long", false)));
        var v2 = new AvroSchemaCompatChecker.RecordSchema("User", List.of(
                new AvroSchemaCompatChecker.Field("id", "long", false),
                new AvroSchemaCompatChecker.Field("email", "string", false)));

        var res = AvroSchemaCompatChecker.check(v1, v2, AvroSchemaCompatChecker.Mode.BACKWARD);
        assertFalse(res.compatible());
        assertEquals(1, res.violations().size());
    }

    @Test
    void fullCompatibilityPassesWhenBothSidesHaveDefaults() {
        var v1 = new AvroSchemaCompatChecker.RecordSchema("Event", List.of(
                new AvroSchemaCompatChecker.Field("id", "string", false)));
        var v2 = new AvroSchemaCompatChecker.RecordSchema("Event", List.of(
                new AvroSchemaCompatChecker.Field("id", "string", false),
                new AvroSchemaCompatChecker.Field("tag", "string", true)));

        assertTrue(AvroSchemaCompatChecker.check(v1, v2, AvroSchemaCompatChecker.Mode.FULL).compatible());
    }
}
