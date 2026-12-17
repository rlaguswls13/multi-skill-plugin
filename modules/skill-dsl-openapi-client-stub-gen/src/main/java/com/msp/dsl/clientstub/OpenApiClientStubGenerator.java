package com.msp.dsl.clientstub;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Pure Java OpenAPI-to-Java HTTP client interface stub generator.
 */
public final class OpenApiClientStubGenerator {

    public record EndpointSpec(String operationId, String httpMethod, String path, String requestBodyType, String responseType) {
        public EndpointSpec {
            if (operationId == null || !operationId.matches("[a-zA-Z_][a-zA-Z0-9_]*")) {
                throw new IllegalArgumentException("Invalid operationId: " + operationId);
            }
            if (httpMethod == null || httpMethod.isBlank()) throw new IllegalArgumentException("httpMethod blank");
            if (path == null || !path.startsWith("/")) throw new IllegalArgumentException("path must start with '/'");
        }
    }

    private static final Pattern PATH_PARAM = Pattern.compile("\\{([a-zA-Z_][a-zA-Z0-9_]*)}");

    private OpenApiClientStubGenerator() {
    }

    public static String generateClientInterface(String packageName, String interfaceName, List<EndpointSpec> endpoints) {
        if (interfaceName == null || !interfaceName.matches("[A-Z][a-zA-Z0-9_]*")) {
            throw new IllegalArgumentException("Invalid interfaceName: " + interfaceName);
        }
        Objects.requireNonNull(endpoints, "endpoints");
        StringBuilder sb = new StringBuilder();
        if (packageName != null && !packageName.isBlank()) {
            sb.append("package ").append(packageName).append(";\n\n");
        }
        sb.append("public interface ").append(interfaceName).append(" {\n\n");
        for (EndpointSpec ep : endpoints) {
            sb.append("    /** ").append(ep.httpMethod().toUpperCase()).append(' ').append(ep.path()).append(" */\n");
            String ret = (ep.responseType() == null || ep.responseType().isBlank()) ? "void" : ep.responseType();
            List<String> params = new ArrayList<>();
            Matcher m = PATH_PARAM.matcher(ep.path());
            while (m.find()) {
                params.add("String " + m.group(1));
            }
            if (ep.requestBodyType() != null && !ep.requestBodyType().isBlank()) {
                params.add(ep.requestBodyType() + " body");
            }
            sb.append("    ").append(ret).append(' ').append(ep.operationId())
                    .append('(').append(String.join(", ", params)).append(");\n\n");
        }
        sb.append("}\n");
        return sb.toString();
    }
}
