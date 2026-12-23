package com.msp.fmt.sarif;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/**
 * Pure Java 21 SARIF v2.1.0 static analysis report JSON builder.
 */
public final class SarifReportBuilder {

    public record Finding(String ruleId, String level, String message, String uri, int startLine) {
        public Finding {
            Objects.requireNonNull(ruleId, "ruleId must not be null");
            Objects.requireNonNull(level, "level must not be null");
            Objects.requireNonNull(message, "message must not be null");
            Objects.requireNonNull(uri, "uri must not be null");
            if (startLine < 1) {
                throw new IllegalArgumentException("startLine must be >= 1");
            }
        }
    }

    private final List<Finding> findings = new ArrayList<>();

    public SarifReportBuilder addFinding(String ruleId, String level, String message, String uri, int startLine) {
        findings.add(new Finding(ruleId, level, message, uri, startLine));
        return this;
    }

    public int findingCount() {
        return findings.size();
    }

    public String toJson(String toolName, String toolVersion) {
        Objects.requireNonNull(toolName, "toolName must not be null");
        Objects.requireNonNull(toolVersion, "toolVersion must not be null");
        StringBuilder sb = new StringBuilder();
        sb.append("{\"version\":\"2.1.0\",\"$schema\":\"https://json.schemastore.org/sarif-2.1.0.json\",");
        sb.append("\"runs\":[{\"tool\":{\"driver\":{\"name\":\"").append(esc(toolName))
                .append("\",\"version\":\"").append(esc(toolVersion)).append("\"}},\"results\":[");
        for (int i = 0; i < findings.size(); i++) {
            if (i > 0) sb.append(',');
            Finding f = findings.get(i);
            sb.append("{\"ruleId\":\"").append(esc(f.ruleId()))
                    .append("\",\"level\":\"").append(esc(f.level()))
                    .append("\",\"message\":{\"text\":\"").append(esc(f.message()))
                    .append("\"},\"locations\":[{\"physicalLocation\":{\"artifactLocation\":{\"uri\":\"")
                    .append(esc(f.uri())).append("\"},\"region\":{\"startLine\":").append(f.startLine())
                    .append("}}}]}");
        }
        sb.append("]}]}");
        return sb.toString();
    }

    private static String esc(String s) {
        return s.replace("\\", "\\\\").replace("\"", "\\\"").replace("\n", "\\n").replace("\r", "\\r");
    }
}
