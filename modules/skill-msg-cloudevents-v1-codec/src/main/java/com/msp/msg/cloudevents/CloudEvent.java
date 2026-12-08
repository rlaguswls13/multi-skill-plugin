package com.msp.msg.cloudevents;

import java.net.URI;
import java.time.Instant;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.regex.Pattern;

/**
 * Immutable CNCF CloudEvents v1.0 envelope record.
 *
 * <p>Enforces CloudEvents v1.0 required attributes ({@code id}, {@code source},
 * {@code specversion = "1.0"}, {@code type}) and extension attribute naming rules
 * ({@code ^[a-z0-9]{1,20}$}).</p>
 */
public record CloudEvent(
        String id,
        URI source,
        String specversion,
        String type,
        String datacontenttype,
        String subject,
        Instant time,
        String data,
        Map<String, String> extensions
) {
    public static final String SPEC_VERSION_1_0 = "1.0";

    private static final Pattern EXTENSION_NAME_PATTERN = Pattern.compile("^[a-z0-9]{1,20}$");
    private static final Set<String> RESERVED_ATTRIBUTES = Set.of(
            "id", "source", "specversion", "type",
            "datacontenttype", "dataschema", "subject", "time", "data", "data_base64"
    );

    public CloudEvent {
        if (id == null || id.isBlank()) {
            throw new IllegalArgumentException("CloudEvent 'id' must not be null or blank");
        }
        if (source == null) {
            throw new IllegalArgumentException("CloudEvent 'source' must not be null");
        }
        if (specversion == null || !SPEC_VERSION_1_0.equals(specversion)) {
            throw new IllegalArgumentException("CloudEvent 'specversion' must be '1.0', got: " + specversion);
        }
        if (type == null || type.isBlank()) {
            throw new IllegalArgumentException("CloudEvent 'type' must not be null or blank");
        }
        if (extensions == null || extensions.isEmpty()) {
            extensions = Map.of();
        } else {
            Map<String, String> copy = new LinkedHashMap<>();
            for (Map.Entry<String, String> entry : extensions.entrySet()) {
                String name = entry.getKey();
                String value = entry.getValue();
                validateExtensionName(name);
                if (value == null) {
                    throw new IllegalArgumentException("Extension value for '" + name + "' must not be null");
                }
                copy.put(name, value);
            }
            extensions = Collections.unmodifiableMap(copy);
        }
    }

    private static void validateExtensionName(String name) {
        if (name == null || !EXTENSION_NAME_PATTERN.matcher(name).matches()) {
            throw new IllegalArgumentException(
                    "Invalid CloudEvents extension name '" + name + "': must match ^[a-z0-9]{1,20}$");
        }
        if (RESERVED_ATTRIBUTES.contains(name)) {
            throw new IllegalArgumentException(
                    "Extension name '" + name + "' collides with reserved CloudEvents attribute");
        }
    }

    public static Builder builder() {
        return new Builder();
    }

    public static final class Builder {
        private String id;
        private URI source;
        private String specversion = SPEC_VERSION_1_0;
        private String type;
        private String datacontenttype;
        private String subject;
        private Instant time;
        private String data;
        private final Map<String, String> extensions = new LinkedHashMap<>();

        private Builder() {
        }

        public Builder id(String id) {
            this.id = id;
            return this;
        }

        public Builder source(URI source) {
            this.source = source;
            return this;
        }

        public Builder source(String sourceUri) {
            Objects.requireNonNull(sourceUri, "sourceUri must not be null");
            this.source = URI.create(sourceUri);
            return this;
        }

        public Builder specversion(String specversion) {
            this.specversion = specversion;
            return this;
        }

        public Builder type(String type) {
            this.type = type;
            return this;
        }

        public Builder datacontenttype(String datacontenttype) {
            this.datacontenttype = datacontenttype;
            return this;
        }

        public Builder subject(String subject) {
            this.subject = subject;
            return this;
        }

        public Builder time(Instant time) {
            this.time = time;
            return this;
        }

        public Builder data(String data) {
            this.data = data;
            return this;
        }

        public Builder extension(String name, String value) {
            this.extensions.put(name, value);
            return this;
        }

        public Builder extensions(Map<String, String> extensions) {
            if (extensions != null) {
                this.extensions.putAll(extensions);
            }
            return this;
        }

        public CloudEvent build() {
            return new CloudEvent(
                    id, source, specversion, type,
                    datacontenttype, subject, time, data, extensions
            );
        }
    }
}
