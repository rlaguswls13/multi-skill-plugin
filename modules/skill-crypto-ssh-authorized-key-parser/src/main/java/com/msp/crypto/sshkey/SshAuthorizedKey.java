package com.msp.crypto.sshkey;

import java.security.GeneralSecurityException;
import java.security.PublicKey;
import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;

/**
 * Parsed OpenSSH {@code authorized_keys} entry including options, key blob, comment, and fingerprints.
 */
public record SshAuthorizedKey(
        SshKeyType keyType,
        Map<String, String> options,
        String rawOptions,
        String base64Blob,
        byte[] keyBlob,
        String comment,
        String sha256Fingerprint,
        String md5Fingerprint
) {

    public SshAuthorizedKey {
        Objects.requireNonNull(keyType, "keyType must not be null");
        Objects.requireNonNull(base64Blob, "base64Blob must not be null");
        Objects.requireNonNull(keyBlob, "keyBlob must not be null");
        Objects.requireNonNull(sha256Fingerprint, "sha256Fingerprint must not be null");
        Objects.requireNonNull(md5Fingerprint, "md5Fingerprint must not be null");
        options = options == null ? Map.of() : Collections.unmodifiableMap(new LinkedHashMap<>(options));
        rawOptions = rawOptions == null ? "" : rawOptions;
        comment = comment == null ? "" : comment;
        keyBlob = keyBlob.clone();
    }

    @Override
    public byte[] keyBlob() {
        return keyBlob.clone();
    }

    /**
     * Converts this OpenSSH key into a JCA {@link PublicKey} (RSA, Ed25519, or EC P-256).
     */
    public PublicKey toPublicKey() throws GeneralSecurityException {
        return SshAuthorizedKeyParser.toPublicKey(this);
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof SshAuthorizedKey other)) return false;
        return keyType == other.keyType
                && options.equals(other.options)
                && rawOptions.equals(other.rawOptions)
                && base64Blob.equals(other.base64Blob)
                && Arrays.equals(keyBlob, other.keyBlob)
                && comment.equals(other.comment)
                && sha256Fingerprint.equals(other.sha256Fingerprint)
                && md5Fingerprint.equals(other.md5Fingerprint);
    }

    @Override
    public int hashCode() {
        return Objects.hash(keyType, options, rawOptions, base64Blob, Arrays.hashCode(keyBlob),
                comment, sha256Fingerprint, md5Fingerprint);
    }
}
