package com.msp.dsl.ghalint;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Pure Java GitHub Actions workflow YAML linter checking SHA action pinning,
 * explicit permissions, script injection in {@code run:} blocks, and job timeouts.
 */
public final class GitHubActionsYamlLinter {

    public enum Severity { WARNING, ERROR }

    public record Finding(int lineNumber, String ruleId, Severity severity, String message) {}

    private static final Pattern USES_PATTERN = Pattern.compile("^\\s*(?:-\\s*)?uses:\\s*[\"']?([^\"'#\\s]+)[\"']?");
    private static final Pattern SHA_40 = Pattern.compile(".*@[0-9a-fA-F]{40}$");
    private static final Pattern UNSAFE_EXPR = Pattern.compile("\\$\\{\\{\\s*github\\.event\\.(issue|pull_request|comment|head_commit)\\.[a-zA-Z0-9_.-]+\\s*}}");

    private GitHubActionsYamlLinter() {
    }

    public static List<Finding> lint(String workflowYaml) {
        Objects.requireNonNull(workflowYaml, "workflowYaml must not be null");
        String[] lines = workflowYaml.replace("\r\n", "\n").split("\n", -1);
        List<Finding> findings = new ArrayList<>();

        boolean hasTopLevelPermissions = false;
        boolean hasTimeoutMinutes = false;
        boolean hasJobs = false;
        boolean inRunBlock = false;
        int runIndent = -1;

        for (int i = 0; i < lines.length; i++) {
            String raw = lines[i];
            String trimmed = raw.trim();
            int lineNo = i + 1;
            if (trimmed.isEmpty() || trimmed.startsWith("#")) {
                continue;
            }
            int indent = leadingSpaces(raw);
            if (inRunBlock && indent <= runIndent && !trimmed.startsWith("-")) {
                inRunBlock = false;
            }

            if (indent == 0 && trimmed.startsWith("permissions:")) {
                hasTopLevelPermissions = true;
            }
            if (indent == 0 && trimmed.equals("jobs:")) {
                hasJobs = true;
            }
            if (trimmed.startsWith("timeout-minutes:")) {
                hasTimeoutMinutes = true;
            }

            Matcher uses = USES_PATTERN.matcher(raw);
            if (uses.find()) {
                String ref = uses.group(1);
                if (!ref.startsWith("./") && !ref.startsWith("docker://") && !SHA_40.matcher(ref).matches()) {
                    findings.add(new Finding(lineNo, "GHA001", Severity.WARNING,
                            "Third-party action should be pinned to a full 40-char commit SHA: " + ref));
                }
            }

            if (trimmed.startsWith("run:") || trimmed.startsWith("- run:")) {
                if (UNSAFE_EXPR.matcher(raw).find()) {
                    findings.add(new Finding(lineNo, "GHA003", Severity.ERROR,
                            "Potential script injection from untrusted github.event expression in run step"));
                }
                if (trimmed.endsWith("|") || trimmed.endsWith(">")) {
                    inRunBlock = true;
                    runIndent = indent;
                }
            } else if (inRunBlock && UNSAFE_EXPR.matcher(raw).find()) {
                findings.add(new Finding(lineNo, "GHA003", Severity.ERROR,
                        "Potential script injection from untrusted github.event expression in multiline run step"));
            }
        }

        if (!hasTopLevelPermissions) {
            findings.add(new Finding(1, "GHA002", Severity.WARNING,
                    "Workflow is missing explicit top-level permissions block"));
        }
        if (hasJobs && !hasTimeoutMinutes) {
            findings.add(new Finding(1, "GHA004", Severity.WARNING,
                    "Jobs should declare timeout-minutes to prevent hung runners"));
        }
        return List.copyOf(findings);
    }

    private static int leadingSpaces(String s) {
        int i = 0;
        while (i < s.length() && s.charAt(i) == ' ') {
            i++;
        }
        return i;
    }
}
