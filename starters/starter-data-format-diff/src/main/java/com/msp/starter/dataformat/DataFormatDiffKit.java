package com.msp.starter.dataformat;

import com.msp.fmt.csvwriter.CsvOptions;
import com.msp.fmt.csvwriter.CsvParser;
import com.msp.fmt.csvwriter.CsvWriter;
import com.msp.fmt.jcs.JcsCanonicalizer;
import com.msp.fmt.jsonmerge.JsonMergePatch;
import com.msp.fmt.jsonpointer.JsonPointer;
import com.msp.fmt.toml.TomlParser;
import com.msp.fmt.toml.TomlWriter;

import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Unified zero-dependency Java 21 facade for Group G11 (Data Formats & Diff/Patch):
 * <ul>
 *   <li>TOML v1.0.0 Parser &amp; Writer ({@link TomlParser}, {@link TomlWriter})</li>
 *   <li>RFC 7396 JSON Merge Patch ({@link JsonMergePatch})</li>
 *   <li>RFC 6901 JSON Pointer Engine ({@link JsonPointer})</li>
 *   <li>RFC 8785 JSON Canonicalization Scheme / JCS ({@link JcsCanonicalizer})</li>
 *   <li>RFC 4180 Formula-Safe CSV Writer &amp; Parser ({@link CsvWriter}, {@link CsvParser})</li>
 * </ul>
 */
public final class DataFormatDiffKit {

    private DataFormatDiffKit() {
    }

    // --- 1. TOML v1.0.0 ---

    public static Map<String, Object> parseToml(String toml) {
        return TomlParser.parse(toml);
    }

    public static String writeToml(Map<String, Object> document) {
        return TomlWriter.write(document);
    }

    // --- 2. RFC 7396 JSON Merge Patch ---

    public static Object applyMergePatch(Object target, Object patch) {
        return JsonMergePatch.apply(target, patch);
    }

    public static Map<String, Object> applyMergePatch(Map<String, Object> target, Map<String, Object> patch) {
        return JsonMergePatch.applyMap(target, patch);
    }

    public static Object diffMergePatch(Object source, Object target) {
        return JsonMergePatch.diff(source, target);
    }

    public static Map<String, Object> diffMergePatch(Map<String, Object> source, Map<String, Object> target) {
        return JsonMergePatch.diffMap(source, target);
    }

    // --- 3. RFC 6901 JSON Pointer ---

    public static JsonPointer compilePointer(String pointer) {
        return JsonPointer.compile(pointer);
    }

    public static Optional<Object> pointerGet(Object document, String pointer) {
        return JsonPointer.evaluate(document, pointer);
    }

    public static Object pointerSet(Object document, String pointer, Object newValue) {
        return JsonPointer.set(document, pointer, newValue);
    }

    public static Object pointerRemove(Object document, String pointer) {
        return JsonPointer.remove(document, pointer);
    }

    // --- 4. RFC 8785 JSON Canonicalization Scheme (JCS) ---

    public static String canonicalizeJson(Object value) {
        return JcsCanonicalizer.canonicalize(value);
    }

    public static byte[] canonicalizeJsonUtf8(Object value) {
        return JcsCanonicalizer.canonicalizeUtf8(value);
    }

    // --- 5. RFC 4180 Formula-Safe CSV ---

    public static String writeSafeCsv(List<? extends List<String>> rows) {
        return CsvWriter.write(rows);
    }

    public static String writeCsv(List<? extends List<String>> rows, CsvOptions options) {
        return CsvWriter.write(rows, options);
    }

    public static List<List<String>> parseCsv(String csv) {
        return CsvParser.parse(csv);
    }

    public static List<List<String>> parseCsv(String csv, char delimiter) {
        return CsvParser.parse(csv, delimiter);
    }
}
