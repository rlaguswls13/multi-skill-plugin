package com.msp.dsl.dockerlint;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Objects;

/**
 * Pure Java Dockerfile instruction parser and security/cache best-practice linter.
 */
public final class DockerfileAstLinter {

    public enum Severity { INFO, WARNING, ERROR }

    public record Instruction(int lineNumber, String keyword, String arguments) {}

    public record LintIssue(int lineNumber, String ruleId, Severity severity, String message) {}

    public record LintReport(List<Instruction> instructions, List<LintIssue> issues) {
        public boolean hasErrors() {
            return issues.stream().anyMatch(i -> i.severity() == Severity.ERROR);
        }
    }

    private DockerfileAstLinter() {
    }

    public static List<Instruction> parse(String dockerfile) {
        Objects.requireNonNull(dockerfile, "dockerfile must not be null");
        String[] lines = dockerfile.replace("\r\n", "\n").split("\n", -1);
        List<Instruction> instructions = new ArrayList<>();
        StringBuilder current = new StringBuilder();
        int startLine = -1;

        for (int i = 0; i < lines.length; i++) {
            String trimmed = lines[i].trim();
            if (current.isEmpty() && (trimmed.isEmpty() || trimmed.startsWith("#"))) {
                continue;
            }
            if (current.isEmpty()) {
                startLine = i + 1;
            }
            boolean continues = trimmed.endsWith("\\");
            if (continues) {
                current.append(trimmed, 0, trimmed.length() - 1).append(' ');
            } else {
                current.append(trimmed);
                String full = current.toString().trim();
                int space = indexOfWhitespace(full);
                String kw = (space < 0 ? full : full.substring(0, space)).toUpperCase(Locale.ROOT);
                String args = space < 0 ? "" : full.substring(space).trim();
                instructions.add(new Instruction(startLine, kw, args));
                current.setLength(0);
            }
        }
        return List.copyOf(instructions);
    }

    public static LintReport lint(String dockerfile) {
        List<Instruction> instructions = parse(dockerfile);
        List<LintIssue> issues = new ArrayList<>();
        boolean hasNonRootUser = false;
        boolean hasFrom = false;

        for (Instruction inst : instructions) {
            switch (inst.keyword()) {
                case "FROM" -> {
                    hasFrom = true;
                    String image = inst.arguments().split("\\s+")[0];
                    if (image.endsWith(":latest") || (!image.contains(":") && !image.contains("@") && !image.equalsIgnoreCase("scratch"))) {
                        issues.add(new LintIssue(inst.lineNumber(), "DL3007", Severity.WARNING,
                                "Avoid unpinned or :latest base image: " + image));
                    }
                }
                case "ADD" -> {
                    if (!inst.arguments().contains(".tar") && !inst.arguments().contains("http://") && !inst.arguments().contains("https://")) {
                        issues.add(new LintIssue(inst.lineNumber(), "DL3020", Severity.WARNING,
                                "Use COPY instead of ADD for files and folders"));
                    }
                }
                case "USER" -> {
                    String u = inst.arguments().trim().toLowerCase(Locale.ROOT);
                    if (!u.equals("root") && !u.equals("0")) {
                        hasNonRootUser = true;
                    } else {
                        issues.add(new LintIssue(inst.lineNumber(), "DL3002", Severity.WARNING,
                                "Last USER should not be root"));
                    }
                }
                case "RUN" -> {
                    String args = inst.arguments();
                    if (args.contains("apt-get install") && !args.contains("--no-install-recommends")) {
                        issues.add(new LintIssue(inst.lineNumber(), "DL3015", Severity.INFO,
                                "Avoid additional packages by specifying --no-install-recommends"));
                    }
                    if (args.startsWith("cd ") || args.contains("&& cd ")) {
                        issues.add(new LintIssue(inst.lineNumber(), "DL3003", Severity.WARNING,
                                "Use WORKDIR to switch to a directory instead of cd"));
                    }
                }
                default -> {
                    // Other instructions are accepted as-is
                }
            }
        }

        if (!hasFrom) {
            issues.add(new LintIssue(1, "DL0001", Severity.ERROR, "Dockerfile must contain at least one FROM instruction"));
        }
        if (hasFrom && !hasNonRootUser) {
            issues.add(new LintIssue(instructions.get(instructions.size() - 1).lineNumber(),
                    "DL3002", Severity.WARNING, "Specify a non-root USER for container security"));
        }
        return new LintReport(instructions, List.copyOf(issues));
    }

    private static int indexOfWhitespace(String s) {
        for (int i = 0; i < s.length(); i++) {
            if (Character.isWhitespace(s.charAt(i))) {
                return i;
            }
        }
        return -1;
    }
}
