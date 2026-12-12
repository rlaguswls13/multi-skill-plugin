package com.msp.obs.otlp;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * OpenTelemetry OTLP Resource descriptor carrying service.name and optional resource attributes.
 */
public record OtlpResource(String serviceName, List<OtlpAttribute> attributes) {

    public OtlpResource {
        if (serviceName == null || serviceName.isBlank()) {
            throw new IllegalArgumentException("serviceName must not be null or blank");
        }
        List<OtlpAttribute> combined = new ArrayList<>();
        boolean hasServiceNameAttr = false;
        if (attributes != null) {
            for (OtlpAttribute attr : attributes) {
                if (attr == null) {
                    throw new IllegalArgumentException("Resource attribute must not be null");
                }
                if ("service.name".equals(attr.key())) {
                    hasServiceNameAttr = true;
                }
                combined.add(attr);
            }
        }
        if (!hasServiceNameAttr) {
            combined.add(0, OtlpAttribute.ofString("service.name", serviceName));
        }
        attributes = Collections.unmodifiableList(combined);
    }

    public static OtlpResource ofService(String serviceName) {
        return new OtlpResource(serviceName, List.of());
    }
}
