package com.msp.cloud.awsarn;

import java.util.Objects;
import java.util.Optional;
import java.util.regex.Pattern;

/**
 * Immutable AWS Amazon Resource Name (ARN) representation supporting strict parsing,
 * validation, resource decomposition ({@code /} or {@code :}), wildcard matching, and fluent building.
 *
 * <p>Canonical format: {@code arn:partition:service:region:account-id:resource}
 */
public final class AwsArn {

    private static final Pattern PARTITION_PATTERN = Pattern.compile("^[a-z0-9-]+$");
    private static final Pattern SERVICE_PATTERN = Pattern.compile("^[a-z0-9-]+$");
    private static final Pattern REGION_PATTERN = Pattern.compile("^[a-z]{2}(-[a-z]+)+-\\d+$|^[a-z0-9-]+$");
    private static final Pattern ACCOUNT_ID_PATTERN = Pattern.compile("^(\\d{12}|aws|aws-marketplace|amazon)$");

    private final String partition;
    private final String service;
    private final String region;
    private final String accountId;
    private final String resource;
    private final String resourceType;
    private final String resourceDelimiter;
    private final String resourceId;

    private AwsArn(String partition, String service, String region, String accountId, String resource) {
        this.partition = validatePartition(partition);
        this.service = validateService(service);
        this.region = validateRegion(region);
        this.accountId = validateAccountId(accountId);
        this.resource = validateResource(resource);

        int colonIdx = this.resource.indexOf(':');
        int slashIdx = this.resource.indexOf('/');
        if (colonIdx == -1 && slashIdx == -1) {
            this.resourceType = "";
            this.resourceDelimiter = "";
            this.resourceId = this.resource;
        } else if (colonIdx != -1 && (slashIdx == -1 || colonIdx < slashIdx)) {
            this.resourceType = this.resource.substring(0, colonIdx);
            this.resourceDelimiter = ":";
            this.resourceId = this.resource.substring(colonIdx + 1);
        } else {
            this.resourceType = this.resource.substring(0, slashIdx);
            this.resourceDelimiter = "/";
            this.resourceId = this.resource.substring(slashIdx + 1);
        }
    }

    /**
     * Strictly parses an AWS ARN string. Throws {@link IllegalArgumentException} if malformed.
     */
    public static AwsArn parse(String arn) {
        if (arn == null || arn.isBlank()) {
            throw new IllegalArgumentException("ARN must not be null or blank");
        }
        String[] parts = arn.split(":", 6);
        if (parts.length < 6) {
            throw new IllegalArgumentException("ARN must have 6 colon-separated components: " + arn);
        }
        if (!"arn".equals(parts[0])) {
            throw new IllegalArgumentException("ARN must start with 'arn:': " + arn);
        }
        return new AwsArn(parts[1], parts[2], parts[3], parts[4], parts[5]);
    }

    public static Optional<AwsArn> tryParse(String arn) {
        try {
            return Optional.of(parse(arn));
        } catch (IllegalArgumentException ex) {
            return Optional.empty();
        }
    }

    public static boolean isValid(String arn) {
        return tryParse(arn).isPresent();
    }

    public static Builder builder() {
        return new Builder();
    }

    public Builder toBuilder() {
        return new Builder()
                .partition(partition)
                .service(service)
                .region(region)
                .accountId(accountId)
                .resource(resource);
    }

    public String partition() {
        return partition;
    }

    public String service() {
        return service;
    }

    public String region() {
        return region;
    }

    public String accountId() {
        return accountId;
    }

    public String resource() {
        return resource;
    }

    /**
     * Resource type prefix before the first {@code /} or {@code :}, or empty string if none
     * (e.g. {@code "role"} in {@code role/Admin}, {@code "function"} in {@code function:my-fn:prod}).
     */
    public String resourceType() {
        return resourceType;
    }

    /**
     * First delimiter between {@code resourceType} and {@code resourceId} ({@code "/"}, {@code ":"}, or {@code ""}).
     */
    public String resourceDelimiter() {
        return resourceDelimiter;
    }

    /**
     * Resource identifier after the first {@code /} or {@code :}, or the entire resource if no delimiter exists.
     */
    public String resourceId() {
        return resourceId;
    }

    public boolean matches(String arnWildcardPattern) {
        return AwsArnMatcher.matches(arnWildcardPattern, this);
    }

    public String toArnString() {
        return "arn:" + partition + ":" + service + ":" + region + ":" + accountId + ":" + resource;
    }

    @Override
    public String toString() {
        return toArnString();
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof AwsArn other)) return false;
        return partition.equals(other.partition)
                && service.equals(other.service)
                && region.equals(other.region)
                && accountId.equals(other.accountId)
                && resource.equals(other.resource);
    }

    @Override
    public int hashCode() {
        return Objects.hash(partition, service, region, accountId, resource);
    }

    private static String validatePartition(String partition) {
        if (partition == null || !PARTITION_PATTERN.matcher(partition).matches()) {
            throw new IllegalArgumentException("Invalid AWS partition: '" + partition + "'");
        }
        return partition;
    }

    private static String validateService(String service) {
        if (service == null || !SERVICE_PATTERN.matcher(service).matches()) {
            throw new IllegalArgumentException("Invalid AWS service: '" + service + "'");
        }
        return service;
    }

    private static String validateRegion(String region) {
        if (region == null || region.isEmpty()) {
            return "";
        }
        if (!REGION_PATTERN.matcher(region).matches()) {
            throw new IllegalArgumentException("Invalid AWS region: '" + region + "'");
        }
        return region;
    }

    private static String validateAccountId(String accountId) {
        if (accountId == null || accountId.isEmpty()) {
            return "";
        }
        if (!ACCOUNT_ID_PATTERN.matcher(accountId).matches()) {
            throw new IllegalArgumentException("Invalid AWS accountId (expected 12 digits, empty, or 'aws'): '" + accountId + "'");
        }
        return accountId;
    }

    private static String validateResource(String resource) {
        if (resource == null || resource.isEmpty()) {
            throw new IllegalArgumentException("ARN resource must not be empty");
        }
        return resource;
    }

    public static final class Builder {
        private String partition = "aws";
        private String service;
        private String region = "";
        private String accountId = "";
        private String resource;

        private Builder() {
        }

        public Builder partition(String partition) {
            this.partition = partition;
            return this;
        }

        public Builder service(String service) {
            this.service = service;
            return this;
        }

        public Builder region(String region) {
            this.region = region == null ? "" : region;
            return this;
        }

        public Builder accountId(String accountId) {
            this.accountId = accountId == null ? "" : accountId;
            return this;
        }

        public Builder resource(String resource) {
            this.resource = resource;
            return this;
        }

        public Builder resourceWithSlash(String resourceType, String resourceId) {
            if (resourceType == null || resourceType.isEmpty()) {
                throw new IllegalArgumentException("resourceType must not be empty");
            }
            if (resourceId == null || resourceId.isEmpty()) {
                throw new IllegalArgumentException("resourceId must not be empty");
            }
            this.resource = resourceType + "/" + resourceId;
            return this;
        }

        public Builder resourceWithColon(String resourceType, String resourceId) {
            if (resourceType == null || resourceType.isEmpty()) {
                throw new IllegalArgumentException("resourceType must not be empty");
            }
            if (resourceId == null || resourceId.isEmpty()) {
                throw new IllegalArgumentException("resourceId must not be empty");
            }
            this.resource = resourceType + ":" + resourceId;
            return this;
        }

        public AwsArn build() {
            return new AwsArn(partition, service, region, accountId, resource);
        }
    }
}
