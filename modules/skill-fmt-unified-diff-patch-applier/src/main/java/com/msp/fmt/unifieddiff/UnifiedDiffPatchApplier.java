package com.msp.fmt.unifieddiff;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * GNU Unified Diff ({@code ---}/{@code +++}/{@code @@}) parser, context verifier, and patch applier.
 */
public final class UnifiedDiffPatchApplier {

    public record Hunk(int oldStart, int oldCount, int newStart, int newCount, List<String> lines) {}

    public record UnifiedPatch(String oldFile, String newFile, List<Hunk> hunks) {}

    private static final Pattern HUNK_HEADER = Pattern.compile("^@@ -(\\d+)(?:,(\\d+))? \\+(\\d+)(?:,(\\d+))? @@.*$");

    private UnifiedDiffPatchApplier() {}

    public static UnifiedPatch parse(String diffText) {
        Objects.requireNonNull(diffText, "diffText cannot be null");
        String[] lines = diffText.replace("\r\n", "\n").split("\n", -1);
        String oldFile = "";
        String newFile = "";
        List<Hunk> hunks = new ArrayList<>();

        int i = 0;
        while (i < lines.length) {
            String line = lines[i];
            if (line.startsWith("--- ")) {
                oldFile = line.substring(4).trim();
                i++;
            } else if (line.startsWith("+++ ")) {
                newFile = line.substring(4).trim();
                i++;
            } else if (line.startsWith("@@ ")) {
                Matcher m = HUNK_HEADER.matcher(line);
                if (!m.matches()) {
                    throw new IllegalArgumentException("Invalid hunk header: " + line);
                }
                int oldStart = Integer.parseInt(m.group(1));
                int oldCount = m.group(2) == null ? 1 : Integer.parseInt(m.group(2));
                int newStart = Integer.parseInt(m.group(3));
                int newCount = m.group(4) == null ? 1 : Integer.parseInt(m.group(4));
                List<String> hunkLines = new ArrayList<>();
                i++;
                while (i < lines.length && !lines[i].startsWith("@@ ")
                        && !lines[i].startsWith("--- ") && !lines[i].startsWith("+++ ")) {
                    String hl = lines[i];
                    if (hl.startsWith(" ") || hl.startsWith("+") || hl.startsWith("-")) {
                        hunkLines.add(hl);
                    }
                    i++;
                }
                hunks.add(new Hunk(oldStart, oldCount, newStart, newCount, List.copyOf(hunkLines)));
            } else {
                i++;
            }
        }
        return new UnifiedPatch(oldFile, newFile, List.copyOf(hunks));
    }

    public static String apply(String originalText, UnifiedPatch patch) {
        Objects.requireNonNull(originalText, "originalText cannot be null");
        Objects.requireNonNull(patch, "patch cannot be null");
        List<String> origLines = originalText.isEmpty()
                ? new ArrayList<>()
                : new ArrayList<>(List.of(originalText.replace("\r\n", "\n").split("\n", -1)));

        List<String> out = new ArrayList<>();
        int origIdx = 0;

        for (Hunk hunk : patch.hunks()) {
            int targetIdx = Math.max(0, hunk.oldStart() - 1);
            if (targetIdx < origIdx || targetIdx > origLines.size()) {
                throw new IllegalArgumentException("Hunk start out of range: " + hunk.oldStart());
            }
            while (origIdx < targetIdx) {
                out.add(origLines.get(origIdx++));
            }
            for (String hl : hunk.lines()) {
                char op = hl.charAt(0);
                String content = hl.substring(1);
                if (op == ' ') {
                    if (origIdx >= origLines.size() || !origLines.get(origIdx).equals(content)) {
                        throw new IllegalArgumentException("Context mismatch at line " + (origIdx + 1));
                    }
                    out.add(origLines.get(origIdx++));
                } else if (op == '-') {
                    if (origIdx >= origLines.size() || !origLines.get(origIdx).equals(content)) {
                        throw new IllegalArgumentException("Delete mismatch at line " + (origIdx + 1));
                    }
                    origIdx++;
                } else if (op == '+') {
                    out.add(content);
                }
            }
        }
        while (origIdx < origLines.size()) {
            out.add(origLines.get(origIdx++));
        }
        return String.join("\n", out);
    }
}
