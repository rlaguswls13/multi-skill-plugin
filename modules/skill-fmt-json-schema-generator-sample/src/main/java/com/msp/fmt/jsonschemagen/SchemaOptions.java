package com.msp.fmt.jsonschemagen;

/**
 * Configuration options for Draft 2020-12 JSON Schema generation.
 *
 * @param title                optional top-level {@code title} keyword (omitted when null or blank)
 * @param additionalProperties value for {@code additionalProperties} on generated object schemas ({@code null} to omit)
 * @param includeSchemaUri     whether to include {@code "$schema": "https://json-schema.org/draft/2020-12/schema"}
 */
public record SchemaOptions(
        String title,
        Boolean additionalProperties,
        boolean includeSchemaUri
) {

    public static SchemaOptions defaults() {
        return new SchemaOptions(null, null, true);
    }

    public static SchemaOptions strict(String title) {
        return new SchemaOptions(title, Boolean.FALSE, true);
    }
}
