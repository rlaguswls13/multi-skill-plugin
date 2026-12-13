package com.msp.crypto.sshkey;

import java.util.Optional;

/**
 * Supported OpenSSH public key algorithm wire identifiers.
 */
public enum SshKeyType {
    SSH_RSA("ssh-rsa"),
    SSH_ED25519("ssh-ed25519"),
    ECDSA_SHA2_NISTP256("ecdsa-sha2-nistp256");

    private final String wireName;

    SshKeyType(String wireName) {
        this.wireName = wireName;
    }

    public String wireName() {
        return wireName;
    }

    public static Optional<SshKeyType> fromWireName(String name) {
        if (name == null) {
            return Optional.empty();
        }
        for (SshKeyType type : values()) {
            if (type.wireName.equals(name)) {
                return Optional.of(type);
            }
        }
        return Optional.empty();
    }
}
