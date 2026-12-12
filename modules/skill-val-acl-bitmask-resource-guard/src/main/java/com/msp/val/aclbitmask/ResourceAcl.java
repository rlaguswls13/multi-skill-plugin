package com.msp.val.aclbitmask;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Immutable resource ACL specification holding owner, group, public, and per-principal
 * allow/deny bitmasks.
 */
public final class ResourceAcl {

    private final String ownerId;
    private final String groupId;
    private final int ownerAllowMask;
    private final int groupAllowMask;
    private final int publicAllowMask;
    private final int ownerDenyMask;
    private final int groupDenyMask;
    private final int publicDenyMask;
    private final Map<String, Integer> principalAllowMasks;
    private final Map<String, Integer> principalDenyMasks;

    private ResourceAcl(Builder builder) {
        this.ownerId = builder.ownerId;
        this.groupId = builder.groupId;
        this.ownerAllowMask = builder.ownerAllowMask;
        this.groupAllowMask = builder.groupAllowMask;
        this.publicAllowMask = builder.publicAllowMask;
        this.ownerDenyMask = builder.ownerDenyMask;
        this.groupDenyMask = builder.groupDenyMask;
        this.publicDenyMask = builder.publicDenyMask;
        this.principalAllowMasks = Collections.unmodifiableMap(new LinkedHashMap<>(builder.principalAllowMasks));
        this.principalDenyMasks = Collections.unmodifiableMap(new LinkedHashMap<>(builder.principalDenyMasks));
    }

    public static Builder builder(String ownerId) {
        return new Builder(ownerId);
    }

    public String ownerId() {
        return ownerId;
    }

    public String groupId() {
        return groupId;
    }

    public int ownerAllowMask() {
        return ownerAllowMask;
    }

    public int groupAllowMask() {
        return groupAllowMask;
    }

    public int publicAllowMask() {
        return publicAllowMask;
    }

    public int ownerDenyMask() {
        return ownerDenyMask;
    }

    public int groupDenyMask() {
        return groupDenyMask;
    }

    public int publicDenyMask() {
        return publicDenyMask;
    }

    public Map<String, Integer> principalAllowMasks() {
        return principalAllowMasks;
    }

    public Map<String, Integer> principalDenyMasks() {
        return principalDenyMasks;
    }

    public static final class Builder {
        private final String ownerId;
        private String groupId;
        private int ownerAllowMask;
        private int groupAllowMask;
        private int publicAllowMask;
        private int ownerDenyMask;
        private int groupDenyMask;
        private int publicDenyMask;
        private final Map<String, Integer> principalAllowMasks = new LinkedHashMap<>();
        private final Map<String, Integer> principalDenyMasks = new LinkedHashMap<>();

        private Builder(String ownerId) {
            if (ownerId == null || ownerId.isBlank()) {
                throw new IllegalArgumentException("ownerId must not be null or blank");
            }
            this.ownerId = ownerId.trim();
        }

        public Builder ownerAllow(int mask) {
            this.ownerAllowMask = AclPermission.validateMask(mask, "ownerAllowMask");
            return this;
        }

        public Builder ownerDeny(int mask) {
            this.ownerDenyMask = AclPermission.validateMask(mask, "ownerDenyMask");
            return this;
        }

        public Builder group(String groupId, int allowMask) {
            if (groupId == null || groupId.isBlank()) {
                throw new IllegalArgumentException("groupId must not be null or blank");
            }
            this.groupId = groupId.trim();
            this.groupAllowMask = AclPermission.validateMask(allowMask, "groupAllowMask");
            return this;
        }

        public Builder groupDeny(int mask) {
            this.groupDenyMask = AclPermission.validateMask(mask, "groupDenyMask");
            return this;
        }

        public Builder publicAllow(int mask) {
            this.publicAllowMask = AclPermission.validateMask(mask, "publicAllowMask");
            return this;
        }

        public Builder publicDeny(int mask) {
            this.publicDenyMask = AclPermission.validateMask(mask, "publicDenyMask");
            return this;
        }

        public Builder principalAllow(String principalId, int mask) {
            if (principalId == null || principalId.isBlank()) {
                throw new IllegalArgumentException("principalId must not be null or blank");
            }
            AclPermission.validateMask(mask, "principalAllowMask");
            this.principalAllowMasks.merge(principalId.trim(), mask, (a, b) -> a | b);
            return this;
        }

        public Builder principalDeny(String principalId, int mask) {
            if (principalId == null || principalId.isBlank()) {
                throw new IllegalArgumentException("principalId must not be null or blank");
            }
            AclPermission.validateMask(mask, "principalDenyMask");
            this.principalDenyMasks.merge(principalId.trim(), mask, (a, b) -> a | b);
            return this;
        }

        public ResourceAcl build() {
            return new ResourceAcl(this);
        }
    }
}
