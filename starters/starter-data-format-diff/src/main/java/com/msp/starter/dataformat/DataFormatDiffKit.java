package com.msp.starter.dataformat;

import com.msp.fmt.csvwriter.CsvOptions;
import com.msp.fmt.csvwriter.CsvParser;
import com.msp.fmt.csvwriter.CsvWriter;
import com.msp.fmt.hocon.HoconParser;
import com.msp.fmt.jcs.JcsCanonicalizer;
import com.msp.fmt.json5.Json5Parser;
import com.msp.fmt.jsonbombguard.BombGuardPolicy;
import com.msp.fmt.jsonbombguard.GuardReport;
import com.msp.fmt.jsonbombguard.JsonBombGuard;
import com.msp.fmt.jsondeepmerge.DeepMergeOptions;
import com.msp.fmt.jsondeepmerge.JsonDeepMerger;
import com.msp.fmt.jsondupkey.DuplicateKeyReport;
import com.msp.fmt.jsondupkey.JsonDuplicateKeyDetector;
import com.msp.fmt.jsonmerge.JsonMergePatch;
import com.msp.fmt.jsonpointer.JsonPointer;
import com.msp.fmt.jsonsax.JsonEvent;
import com.msp.fmt.jsonsax.JsonPullParser;
import com.msp.fmt.jsonsax.JsonSaxHandler;
import com.msp.fmt.jsonschemagen.JsonSchemaGenerator;
import com.msp.fmt.jsonschemagen.SchemaOptions;
import com.msp.fmt.jsontransform.JsonTransformer;
import com.msp.fmt.jsontransform.TransformSpec;
import com.msp.fmt.toml.TomlParser;
import com.msp.fmt.toml.TomlWriter;
import com.msp.fmt.yamljson.YamlComment;
import com.msp.fmt.yamljson.YamlDocumentWithComments;
import com.msp.fmt.yamljson.YamlJsonConverter;
import com.msp.fmt.yamlmultidoc.YamlDocument;
import com.msp.fmt.yamlmultidoc.YamlMultiDocSplitter;

import java.io.IOException;
import java.io.Reader;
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

    // --- 6. JSON5 / JSONC Lenient Parser (Batch 2) ---

    public static Object parseJson5(String json5) {
        return Json5Parser.parse(json5);
    }

    public static Map<String, Object> parseJson5Object(String json5) {
        return Json5Parser.parseObject(json5);
    }

    public static List<Object> parseJson5Array(String json5) {
        return Json5Parser.parseArray(json5);
    }

    // --- 7. HOCON-Lite Config Parser (Batch 2) ---

    public static Map<String, Object> parseHocon(String hocon) {
        return HoconParser.parse(hocon);
    }

    public static Map<String, Object> parseHocon(String hocon, Map<String, ?> externalVars) {
        return HoconParser.parse(hocon, externalVars);
    }

    // --- 8. Draft 2020-12 JSON Schema Generator from Samples (Batch 2) ---

    public static Map<String, Object> inferJsonSchema(Object sample) {
        return JsonSchemaGenerator.generate(sample);
    }

    public static Map<String, Object> inferJsonSchema(List<?> samples) {
        return JsonSchemaGenerator.generate(samples);
    }

    public static Map<String, Object> inferJsonSchema(List<?> samples, SchemaOptions options) {
        return JsonSchemaGenerator.generate(samples, options);
    }

    // --- 9. O(1)-Memory Streaming JSON SAX / Pull Parser (Batch 2) ---

    public static void streamJson(Reader reader, JsonSaxHandler handler) throws IOException {
        JsonPullParser.parse(reader, handler);
    }

    public static void streamJson(String json, JsonSaxHandler handler) {
        JsonPullParser.parse(json, handler);
    }

    public static List<JsonEvent> tokenizeJson(Reader reader) throws IOException {
        return JsonPullParser.readAll(reader);
    }

    // --- 10. Jolt-Lite Declarative JSON Transformer (Batch 2) ---

    public static Object transformJson(Object input, TransformSpec spec) {
        return JsonTransformer.transform(input, spec);
    }

    public static Object transformJson(Object input, List<Map<String, Object>> specList) {
        return JsonTransformer.transform(input, specList);
    }

    public static Map<String, Object> shiftJson(Map<String, Object> input, Map<String, Object> shiftSpec) {
        return JsonTransformer.shift(input, shiftSpec);
    }

    // --- 11. Strategy-Based JSON Deep Merger (Batch 3) ---

    public static Map<String, Object> deepMergeJson(
            Map<String, Object> base,
            Map<String, Object> override,
            DeepMergeOptions options) {
        return JsonDeepMerger.merge(base, override, options);
    }

    public static Map<String, Object> deepMergeJsonAll(
            List<Map<String, Object>> layers,
            DeepMergeOptions options) {
        return JsonDeepMerger.mergeAll(layers, options);
    }

    public static String deepMergeJsonString(
            String baseJson,
            String overrideJson,
            DeepMergeOptions options) {
        return JsonDeepMerger.mergeJson(baseJson, overrideJson, options);
    }

    // --- 12. JSON Duplicate Key Detector (Batch 3) ---

    public static DuplicateKeyReport scanDuplicateJsonKeys(String json) {
        return JsonDuplicateKeyDetector.scan(json);
    }

    public static boolean hasDuplicateJsonKeys(String json) {
        return JsonDuplicateKeyDetector.hasDuplicateKeys(json);
    }

    public static void assertNoDuplicateJsonKeys(String json) {
        JsonDuplicateKeyDetector.assertNoDuplicates(json);
    }

    // --- 13. JSON Depth & Size Bomb Guard (Batch 3) ---

    public static GuardReport inspectJsonBomb(String json, BombGuardPolicy policy) {
        return JsonBombGuard.inspect(json, policy);
    }

    public static GuardReport inspectJsonBomb(byte[] utf8Bytes, BombGuardPolicy policy) {
        return JsonBombGuard.inspect(utf8Bytes, policy);
    }

    public static Object guardAndParseJson(String json, BombGuardPolicy policy) {
        return JsonBombGuard.guardAndParse(json, policy);
    }

    public static Object guardAndParseJson(byte[] utf8Bytes, BombGuardPolicy policy) {
        return JsonBombGuard.guardAndParse(utf8Bytes, policy);
    }

    // --- 14. YAML Multi-Document Splitter & Anchor Resolver (Batch 3) ---

    public static List<String> splitYamlDocuments(String yamlStream) {
        return YamlMultiDocSplitter.splitRaw(yamlStream);
    }

    public static String mergeYamlDocuments(List<String> documents) {
        return YamlMultiDocSplitter.mergeRaw(documents);
    }

    public static List<Object> parseAllYamlDocuments(String yamlStream) {
        return YamlMultiDocSplitter.parseAll(yamlStream);
    }

    public static List<YamlDocument> splitAndResolveYaml(String yamlStream) {
        return YamlMultiDocSplitter.splitAndResolve(yamlStream);
    }

    // --- 15. Bidirectional YAML <-> JSON Converter (Batch 3) ---

    public static String yamlToJson(String yaml) {
        return YamlJsonConverter.yamlToJson(yaml);
    }

    public static String yamlToJson(String yaml, boolean pretty) {
        return YamlJsonConverter.yamlToJson(yaml, pretty);
    }

    public static String jsonToYaml(String json) {
        return YamlJsonConverter.jsonToYaml(json);
    }

    public static YamlDocumentWithComments parseYamlWithComments(String yaml) {
        return YamlJsonConverter.parseYamlWithComments(yaml);
    }

    public static String toYamlWithComments(Object value, List<YamlComment> comments) {
        return YamlJsonConverter.toYamlWithComments(value, comments);
    }

    // --- 16. XML Canonicalization C14N Lite (Batch 4) ---

    public static String canonicalizeXml(String xml) {
        return com.msp.fmt.xmlc14n.XmlCanonicalizerLite.canonicalize(xml);
    }

    // --- 17. XML XPath Lite Evaluator (Batch 4) ---

    public static com.msp.fmt.xmlxpath.XmlXpathLiteEvaluator xmlXpath(String xml) {
        return com.msp.fmt.xmlxpath.XmlXpathLiteEvaluator.ofXml(xml);
    }

    // --- 18. XXE-Safe XML Factory (Batch 4) ---

    public static org.w3c.dom.Document parseSafeXmlDom(String xml) {
        return com.msp.fmt.xmlxxe.XxeSafeXmlFactory.parseSafeDom(xml);
    }

    // --- 19. XML to JSON Converter (Batch 4) ---

    public static String xmlToJson(String xml) {
        return com.msp.fmt.xmltojson.XmlToJsonConverter.toJson(xml);
    }

    // --- 20. Unicode Escaped .properties Codec (Batch 4) ---

    public static String encodeUnicodeProperties(Map<String, String> entries, boolean escapeNonAscii) {
        return com.msp.fmt.propsunicode.UnicodePropertiesCodec.encode(entries, escapeNonAscii);
    }

    public static Map<String, String> decodeUnicodeProperties(String propertiesText) {
        return com.msp.fmt.propsunicode.UnicodePropertiesCodec.decode(propertiesText);
    }

    // --- 21. CSV to JSON/NDJSON Mapper (Batch 5) ---

    public static String csvToNdjson(String csv, boolean inferTypes) {
        return com.msp.fmt.csvjson.CsvToNdjsonMapper.toNdjson(csv, inferTypes);
    }

    // --- 22. TSV Parquet Schema Inferrer (Batch 5) ---

    public static List<com.msp.fmt.tsvschema.TsvParquetSchemaInfer.ColumnSchema> inferTsvSchema(String tsv) {
        return com.msp.fmt.tsvschema.TsvParquetSchemaInfer.infer(tsv);
    }

    // --- 23. RFC 6350 vCard 4.0 Codec (Batch 5) ---

    public static String encodeVCard(com.msp.fmt.vcard.VCardRfc6350Codec.VCard card) {
        return com.msp.fmt.vcard.VCardRfc6350Codec.encode(card);
    }

    public static com.msp.fmt.vcard.VCardRfc6350Codec.VCard decodeVCard(String text) {
        return com.msp.fmt.vcard.VCardRfc6350Codec.decode(text);
    }

    // --- 24. RFC 2849 LDIF Codec (Batch 5) ---

    public static List<com.msp.fmt.ldif.LdifEntryCodec.LdifEntry> parseLdif(String ldif) {
        return com.msp.fmt.ldif.LdifEntryCodec.parse(ldif);
    }

    // --- 25. Multipart MIME Email Parser (Batch 5) ---

    public static com.msp.fmt.mimeemail.MultipartMimeEmailParser.MimeMessage parseMimeEmail(String rawEmail) {
        return com.msp.fmt.mimeemail.MultipartMimeEmailParser.parse(rawEmail);
    }

    // --- 26. HAR Archive Analyzer (Batch 6) ---

    public static com.msp.fmt.har.HarArchiveAnalyzer.HarSummary analyzeHarJson(String harJson, int topSlowest) {
        return com.msp.fmt.har.HarArchiveAnalyzer.analyze(
                com.msp.fmt.har.HarArchiveAnalyzer.parseEntries(harJson), topSlowest);
    }

    // --- 27. OpenAPI 3.x Spec Lite Validator (Batch 6) ---

    public static com.msp.fmt.openapi.OpenApiSpecLiteValidator.ValidationReport validateOpenApiSpec(
            Map<String, Object> spec) {
        return com.msp.fmt.openapi.OpenApiSpecLiteValidator.validate(spec);
    }

    // --- 28. Swagger Path Diff Checker (Batch 6) ---

    public static com.msp.fmt.swaggerdiff.SwaggerPathDiffChecker.DiffReport diffSwaggerPaths(
            Map<String, java.util.Set<String>> before, Map<String, java.util.Set<String>> after) {
        return com.msp.fmt.swaggerdiff.SwaggerPathDiffChecker.diff(before, after);
    }

    // --- 29. GraphQL SDL Schema Diff (Batch 6) ---

    public static List<com.msp.fmt.gqldiff.GraphQlSdlSchemaDiff.SchemaChange> diffGraphQlSdl(
            String oldSdl, String newSdl) {
        return com.msp.fmt.gqldiff.GraphQlSdlSchemaDiff.diff(oldSdl, newSdl);
    }

    // --- 30. Protobuf Proto3 Parser Lite (Batch 6) ---

    public static com.msp.fmt.proto3.Proto3ParserLite.ProtoFile parseProto3(String protoSource) {
        return com.msp.fmt.proto3.Proto3ParserLite.parse(protoSource);
    }

    // --- 31. Avro Schema Compatibility Checker (Batch 7) ---

    public static com.msp.fmt.avrocompat.AvroSchemaCompatChecker.CompatibilityResult checkAvroCompatibility(
            com.msp.fmt.avrocompat.AvroSchemaCompatChecker.RecordSchema oldSchema,
            com.msp.fmt.avrocompat.AvroSchemaCompatChecker.RecordSchema newSchema,
            com.msp.fmt.avrocompat.AvroSchemaCompatChecker.Mode mode) {
        return com.msp.fmt.avrocompat.AvroSchemaCompatChecker.check(oldSchema, newSchema, mode);
    }

    // --- 32. GFM Markdown Table Parser (Batch 7) ---

    public static com.msp.fmt.mdtable.MarkdownTableParser.ParsedTable parseMarkdownTable(String markdownTable) {
        return com.msp.fmt.mdtable.MarkdownTableParser.parse(markdownTable);
    }

    // --- 33. AsciiDoc Header & TOC Parser (Batch 7) ---

    public static com.msp.fmt.asciidoc.AsciiDocHeaderTocParser.ParsedAsciiDoc parseAsciiDoc(String adoc) {
        return com.msp.fmt.asciidoc.AsciiDocHeaderTocParser.parse(adoc);
    }

    // --- 34. reStructuredText Directive Parser (Batch 7) ---

    public static com.msp.fmt.rst.RstDirectiveParserLite.ParsedRst parseRst(String rst) {
        return com.msp.fmt.rst.RstDirectiveParserLite.parse(rst);
    }

    // --- 35. GNU Unified Diff Patch Applier (Batch 7) ---

    public static String applyUnifiedDiff(String originalText, String diffText) {
        var patch = com.msp.fmt.unifieddiff.UnifiedDiffPatchApplier.parse(diffText);
        return com.msp.fmt.unifieddiff.UnifiedDiffPatchApplier.apply(originalText, patch);
    }

    // --- 36–40. Batch 8 Expansion ---

    public static com.msp.fmt.mapdiff.StructuredMapDiffReport.DiffReport diffStructuredMaps(
            Map<String, ?> before, Map<String, ?> after) {
        return com.msp.fmt.mapdiff.StructuredMapDiffReport.diff(before, after);
    }

    public static <T, ID> com.msp.fmt.listdiff.ListIdReorderDiff.ListDiff<T, ID> diffListById(
            List<T> before, List<T> after, java.util.function.Function<T, ID> idExtractor) {
        return com.msp.fmt.listdiff.ListIdReorderDiff.diff(before, after, idExtractor);
    }

    public static com.msp.fmt.tablediff.TableRowKeyDiffEngine.TableDiffReport diffTableRows(
            List<Map<String, String>> beforeRows, List<Map<String, String>> afterRows, String keyColumn) {
        return com.msp.fmt.tablediff.TableRowKeyDiffEngine.diff(beforeRows, afterRows, keyColumn);
    }

    public static com.msp.fmt.fixedwidth.FixedWidthCopybookCodec newFixedWidthCodec(
            List<com.msp.fmt.fixedwidth.FixedWidthCopybookCodec.FieldSpec> fields) {
        return new com.msp.fmt.fixedwidth.FixedWidthCopybookCodec(fields);
    }

    public static List<com.msp.fmt.edi.EdiX12EdifactTokenizer.EdiSegment> tokenizeEdi(
            String payload, com.msp.fmt.edi.EdiX12EdifactTokenizer.Standard standard) {
        return com.msp.fmt.edi.EdiX12EdifactTokenizer.tokenize(payload, standard);
    }

    // --- 41–45. Batch 9 Expansion ---

    public static com.msp.fmt.swiftmt.SwiftMtMessageParser.SwiftMessage parseSwiftMt(String raw) {
        return com.msp.fmt.swiftmt.SwiftMtMessageParser.parse(raw);
    }

    public static com.msp.fmt.hl7v2.Hl7V2PipeMessageParser.Hl7Message parseHl7V2(String raw) {
        return com.msp.fmt.hl7v2.Hl7V2PipeMessageParser.parse(raw);
    }

    public static String geoJsonToWkt(String geoJson) {
        return com.msp.fmt.geojsonwkt.GeoJsonWktConverter.geoJsonToWkt(geoJson);
    }

    public static String wktToGeoJson(String wkt) {
        return com.msp.fmt.geojsonwkt.GeoJsonWktConverter.wktToGeoJson(wkt);
    }

    public static com.msp.fmt.svgpath.SvgPathCommandParser.BoundingBox svgPathBoundingBox(String d) {
        return com.msp.fmt.svgpath.SvgPathCommandParser.computeBoundingBox(d);
    }

    public static String sanitizeCssInlineStyle(String style, java.util.Set<String> allowedProperties) {
        return com.msp.fmt.cssstyle.CssInlineStyleParser.sanitize(style, allowedProperties);
    }

    // --- 46–50. Batch 10 Expansion ---

    public static com.msp.fmt.securitytxt.SecurityTxtCodec.Document parseSecurityTxt(String content) {
        return com.msp.fmt.securitytxt.SecurityTxtCodec.parse(content);
    }

    public static com.msp.fmt.sbomcdx.CycloneDxSbomLiteBuilder newCycloneDxSbomBuilder() {
        return new com.msp.fmt.sbomcdx.CycloneDxSbomLiteBuilder();
    }

    public static com.msp.fmt.sarif.SarifReportBuilder newSarifReportBuilder() {
        return new com.msp.fmt.sarif.SarifReportBuilder();
    }

    public static com.msp.fmt.junitxml.JunitXmlReportParser.TestSuiteReport parseJunitXmlReport(String xml) {
        return com.msp.fmt.junitxml.JunitXmlReportParser.parse(xml);
    }

    public static com.msp.fmt.covparser.LcovJacocoCoverageParser.CoverageSummary parseLcovCoverage(String lcov) {
        return com.msp.fmt.covparser.LcovJacocoCoverageParser.parseLcov(lcov);
    }
}
