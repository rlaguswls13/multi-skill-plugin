package com.msp.fmt.jsondupkey;

/**
 * Single duplicate object key occurrence detected during JSON scanning.
 *
 * @param jsonPointer           RFC 6901 JSON Pointer to the duplicate key (e.g. {@code /users/1/role})
 * @param key                   Unescaped JSON object key name
 * @param firstLine             1-based line number of the first declaration
 * @param firstColumn           1-based column number of the first declaration
 * @param duplicateLine         1-based line number of the duplicate declaration
 * @param duplicateColumn       1-based column number of the duplicate declaration
 * @param firstValueSnippet     Raw JSON text snippet of the first value
 * @param duplicateValueSnippet Raw JSON text snippet of the conflicting duplicate value
 */
public record DuplicateKeyFinding(
        String jsonPointer,
        String key,
        int firstLine,
        int firstColumn,
        int duplicateLine,
        int duplicateColumn,
        String firstValueSnippet,
        String duplicateValueSnippet
) {
}
