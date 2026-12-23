package com.msp.fmt.sbomcdx;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/**
 * Pure Java 21 lightweight CycloneDX 1.5 JSON SBOM document builder.
 */
public final class CycloneDxSbomLiteBuilder {

    public record Component(String type, String name, String version, String purl) {
        public Component {
            Objects.requireNonNull(type, "type must not be null");
            Objects.requireNonNull(name, "name must not be null");
            Objects.requireNonNull(version, "version must not be null");
            purl = purl == null ? "" : purl;
        }
    }

    private final List<Component> components = new ArrayList<>();

    public CycloneDxSbomLiteBuilder component(String type, String name, String version, String purl) {
        components.add(new Component(type, name, version, purl));
        return this;
    }

    public CycloneDxSbomLiteBuilder addLibrary(String name, String version, String purl) {
        return component("library", name, version, purl);
    }

    public int componentCount() {
        return components.size();
    }

    public String toJson(String appName, String appVersion) {
        Objects.requireNonNull(appName, "appName must not be null");
        Objects.requireNonNull(appVersion, "appVersion must not be null");
        StringBuilder sb = new StringBuilder();
        sb.append("{\"bomFormat\":\"CycloneDX\",\"specVersion\":\"1.5\",\"version\":1,");
        sb.append("\"metadata\":{\"component\":{\"type\":\"application\",\"name\":\"")
                .append(esc(appName)).append("\",\"version\":\"").append(esc(appVersion)).append("\"}},");
        sb.append("\"components\":[");
        for (int i = 0; i < components.size(); i++) {
            if (i > 0) sb.append(',');
            Component c = components.get(i);
            sb.append("{\"type\":\"").append(esc(c.type()))
                    .append("\",\"name\":\"").append(esc(c.name()))
                    .append("\",\"version\":\"").append(esc(c.version())).append('"');
            if (!c.purl().isEmpty()) {
                sb.append(",\"purl\":\"").append(esc(c.purl())).append('"');
            }
            sb.append('}');
        }
        sb.append("]}");
        return sb.toString();
    }

    private static String esc(String s) {
        return s.replace("\\", "\\\\").replace("\"", "\\\"").replace("\n", "\\n").replace("\r", "\\r");
    }
}
