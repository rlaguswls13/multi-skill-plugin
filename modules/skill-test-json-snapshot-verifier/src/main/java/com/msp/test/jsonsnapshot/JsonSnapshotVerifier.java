package com.msp.test.jsonsnapshot;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.TreeSet;

/**
 * Golden-file JSON snapshot verifier supporting key-order-insensitive comparison,
 * ignored dynamic fields (by field name such as {@code timestamp}, {@code requestId} or by JSON path
 * such as {@code $.meta.timestamp}), update-snapshot mode, and structured diff reporting.
 */
public final class JsonSnapshotVerifier {

    private final Set<String> ignoredFields;
    private final boolean updateSnapshots;

    private JsonSnapshotVerifier(Set<String> ignoredFields, boolean updateSnapshots) {
        this.ignoredFields = Collections.unmodifiableSet(new LinkedHashSet<>(ignoredFields));
        this.updateSnapshots = updateSnapshots;
    }

    public static JsonSnapshotVerifier create() {
        return new JsonSnapshotVerifier(Set.of(), false);
    }

    public static Builder builder() {
        return new Builder();
    }

    public Set<String> ignoredFields() {
        return ignoredFields;
    }

    public boolean isUpdateSnapshots() {
        return updateSnapshots;
    }

    /**
     * Compares two JSON strings in memory, ignoring object key order and configured dynamic fields.
     */
    public SnapshotVerificationResult compareJson(String expectedJson, String actualJson) {
        Objects.requireNonNull(expectedJson, "expectedJson must not be null");
        Objects.requireNonNull(actualJson, "actualJson must not be null");

        JsonTree.Node expected = JsonTree.parse(expectedJson);
        JsonTree.Node actual = JsonTree.parse(actualJson);

        List<SnapshotDiff> diffs = new ArrayList<>();
        diffNodes("$", expected, actual, diffs);
        return new SnapshotVerificationResult(diffs.isEmpty(), false, diffs);
    }

    /**
     * Verifies {@code actualJson} against the golden file at {@code snapshotFile}.
     * When {@code updateSnapshots} is enabled, writes canonical pretty-printed actual JSON
     * to {@code snapshotFile} (creating parent directories if needed) and returns an updated result.
     */
    public SnapshotVerificationResult verify(Path snapshotFile, String actualJson) {
        Objects.requireNonNull(snapshotFile, "snapshotFile must not be null");
        Objects.requireNonNull(actualJson, "actualJson must not be null");

        JsonTree.Node actualNode = JsonTree.parse(actualJson);

        if (updateSnapshots) {
            writeSnapshot(snapshotFile, actualNode);
            return new SnapshotVerificationResult(true, true, List.of());
        }

        if (!Files.exists(snapshotFile)) {
            SnapshotDiff missingFileDiff = new SnapshotDiff(
                    "$",
                    SnapshotDiff.DiffType.MISSING,
                    "<snapshot file: " + snapshotFile + ">",
                    actualNode.compactDisplay()
            );
            return new SnapshotVerificationResult(false, false, List.of(missingFileDiff));
        }

        String expectedJson;
        try {
            expectedJson = Files.readString(snapshotFile, StandardCharsets.UTF_8);
        } catch (IOException e) {
            throw new UncheckedIOException("Failed to read snapshot file: " + snapshotFile, e);
        }
        return compareJson(expectedJson, actualJson);
    }

    /**
     * Asserts that {@code actualJson} matches {@code expectedJson}, throwing {@link AssertionError}
     * with a structured diff report on mismatch.
     */
    public void assertMatches(String expectedJson, String actualJson) {
        SnapshotVerificationResult result = compareJson(expectedJson, actualJson);
        if (!result.matched()) {
            throw new AssertionError(result.report());
        }
    }

    /**
     * Asserts that {@code actualJson} matches the golden file at {@code snapshotFile}
     * (or updates the golden file when {@code updateSnapshots} is enabled).
     */
    public SnapshotVerificationResult assertMatches(Path snapshotFile, String actualJson) {
        SnapshotVerificationResult result = verify(snapshotFile, actualJson);
        if (!result.matched()) {
            throw new AssertionError(result.report());
        }
        return result;
    }

    private void writeSnapshot(Path snapshotFile, JsonTree.Node node) {
        try {
            Path parent = snapshotFile.getParent();
            if (parent != null) {
                Files.createDirectories(parent);
            }
            Files.writeString(snapshotFile, JsonTree.formatPretty(node), StandardCharsets.UTF_8);
        } catch (IOException e) {
            throw new UncheckedIOException("Failed to write snapshot file: " + snapshotFile, e);
        }
    }

    private void diffNodes(String path, JsonTree.Node expected, JsonTree.Node actual, List<SnapshotDiff> diffs) {
        if (!expected.getClass().equals(actual.getClass())) {
            diffs.add(new SnapshotDiff(
                    path,
                    SnapshotDiff.DiffType.TYPE_MISMATCH,
                    expected.typeName() + "(" + expected.compactDisplay() + ")",
                    actual.typeName() + "(" + actual.compactDisplay() + ")"
            ));
            return;
        }

        if (expected instanceof JsonTree.ObjectNode expObj && actual instanceof JsonTree.ObjectNode actObj) {
            Map<String, JsonTree.Node> expFields = expObj.fields();
            Map<String, JsonTree.Node> actFields = actObj.fields();
            Set<String> allKeys = new TreeSet<>();
            allKeys.addAll(expFields.keySet());
            allKeys.addAll(actFields.keySet());

            for (String key : allKeys) {
                String childPath = path + "." + key;
                if (isIgnored(key, childPath)) {
                    continue;
                }
                boolean inExp = expFields.containsKey(key);
                boolean inAct = actFields.containsKey(key);
                if (inExp && !inAct) {
                    diffs.add(new SnapshotDiff(childPath, SnapshotDiff.DiffType.MISSING, expFields.get(key).compactDisplay(), null));
                } else if (!inExp && inAct) {
                    diffs.add(new SnapshotDiff(childPath, SnapshotDiff.DiffType.EXTRA, null, actFields.get(key).compactDisplay()));
                } else {
                    diffNodes(childPath, expFields.get(key), actFields.get(key), diffs);
                }
            }
        } else if (expected instanceof JsonTree.ArrayNode expArr && actual instanceof JsonTree.ArrayNode actArr) {
            int max = Math.max(expArr.elements().size(), actArr.elements().size());
            for (int i = 0; i < max; i++) {
                String elemPath = path + "[" + i + "]";
                if (i >= expArr.elements().size()) {
                    diffs.add(new SnapshotDiff(elemPath, SnapshotDiff.DiffType.EXTRA, null, actArr.elements().get(i).compactDisplay()));
                } else if (i >= actArr.elements().size()) {
                    diffs.add(new SnapshotDiff(elemPath, SnapshotDiff.DiffType.MISSING, expArr.elements().get(i).compactDisplay(), null));
                } else {
                    diffNodes(elemPath, expArr.elements().get(i), actArr.elements().get(i), diffs);
                }
            }
        } else if (expected instanceof JsonTree.StringNode expStr && actual instanceof JsonTree.StringNode actStr) {
            if (!expStr.value().equals(actStr.value())) {
                diffs.add(new SnapshotDiff(path, SnapshotDiff.DiffType.VALUE_MISMATCH, expStr.compactDisplay(), actStr.compactDisplay()));
            }
        } else if (expected instanceof JsonTree.NumberNode expNum && actual instanceof JsonTree.NumberNode actNum) {
            if (expNum.value().compareTo(actNum.value()) != 0) {
                diffs.add(new SnapshotDiff(path, SnapshotDiff.DiffType.VALUE_MISMATCH, expNum.raw(), actNum.raw()));
            }
        } else if (expected instanceof JsonTree.BooleanNode expBool && actual instanceof JsonTree.BooleanNode actBool) {
            if (expBool.value() != actBool.value()) {
                diffs.add(new SnapshotDiff(path, SnapshotDiff.DiffType.VALUE_MISMATCH, expBool.compactDisplay(), actBool.compactDisplay()));
            }
        }
        // NullNode == NullNode -> no diff
    }

    private boolean isIgnored(String fieldName, String fullPath) {
        if (ignoredFields.contains(fieldName) || ignoredFields.contains(fullPath)) {
            return true;
        }
        String withoutRoot = fullPath.startsWith("$.") ? fullPath.substring(2) : fullPath;
        return ignoredFields.contains(withoutRoot);
    }

    public static final class Builder {
        private final Set<String> ignoredFields = new LinkedHashSet<>();
        private boolean updateSnapshots = false;

        public Builder ignoreFields(String... fieldNames) {
            Objects.requireNonNull(fieldNames, "fieldNames must not be null");
            for (String f : fieldNames) {
                if (f != null && !f.isBlank()) {
                    ignoredFields.add(f.trim());
                }
            }
            return this;
        }

        public Builder updateSnapshots(boolean updateSnapshots) {
            this.updateSnapshots = updateSnapshots;
            return this;
        }

        public JsonSnapshotVerifier build() {
            return new JsonSnapshotVerifier(ignoredFields, updateSnapshots);
        }
    }
}
