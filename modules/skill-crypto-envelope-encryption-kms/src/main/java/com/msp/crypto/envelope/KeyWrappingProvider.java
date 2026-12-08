package com.msp.crypto.envelope;

import java.security.GeneralSecurityException;

/**
 * Pluggable Key Encryption Key (KEK) provider contract (e.g., AWS KMS, GCP KMS, HSM, or local KEK store)
 * responsible for wrapping and unwrapping per-record Data Encryption Keys (DEKs).
 */
public interface KeyWrappingProvider {

    /**
     * Returns the identifier of the currently active KEK used for new {@link #wrap(byte[])} operations.
     */
    String activeKeyId();

    /**
     * Wraps a plaintext DEK under the currently active KEK.
     */
    WrappedDek wrap(byte[] plaintextDek) throws GeneralSecurityException;

    /**
     * Unwraps a previously wrapped DEK using the KEK identified by {@link WrappedDek#keyId()}.
     */
    byte[] unwrap(WrappedDek wrappedDek) throws GeneralSecurityException;
}
