package com.msp.crypto.webauthn;

import java.nio.ByteBuffer;
import java.util.Arrays;
import java.util.Base64;
import java.util.Optional;

/**
 * Pure Java 21 binary parser for WebAuthn FIDO2 AuthenticatorData (W3C WebAuthn Level 3).
 * <p>
 * Parses the mandatory 37-byte header (32-byte {@code rpIdHash}, 1-byte {@code flags},
 * 4-byte unsigned big-endian {@code signCount}) as well as optional {@code attestedCredentialData}
 * (16-byte AAGUID, 2-byte credentialIdLength, credentialId, COSE CBOR public key) and
 * CBOR {@code extensions} when {@code AT}/{@code ED} flags are set.
 */
public final class AuthenticatorDataParser {

    public static final int MIN_LENGTH = 37;
    private static final int ATTESTED_HEADER_MIN_LENGTH = 18; // 16-byte AAGUID + 2-byte credentialIdLen

    private AuthenticatorDataParser() {
    }

    public static AuthenticatorData parseBase64Url(String base64UrlAuthData) {
        if (base64UrlAuthData == null || base64UrlAuthData.isBlank()) {
            throw new IllegalArgumentException("base64UrlAuthData must not be null or blank");
        }
        byte[] raw = Base64.getUrlDecoder().decode(base64UrlAuthData);
        return parse(raw);
    }

    public static AuthenticatorData parse(byte[] authData) {
        if (authData == null || authData.length < MIN_LENGTH) {
            throw new IllegalArgumentException(
                    "AuthenticatorData must be at least " + MIN_LENGTH + " bytes, got "
                            + (authData == null ? "null" : authData.length));
        }

        byte[] rpIdHash = Arrays.copyOfRange(authData, 0, 32);
        AuthenticatorFlags flags = AuthenticatorFlags.fromByte(authData[32]);
        long signCount = Integer.toUnsignedLong(ByteBuffer.wrap(authData, 33, 4).getInt());

        int offset = MIN_LENGTH;
        Optional<AttestedCredentialData> attested = Optional.empty();
        Optional<byte[]> extensions = Optional.empty();

        if (flags.attestedCredentialDataIncluded()) {
            if (authData.length - offset < ATTESTED_HEADER_MIN_LENGTH) {
                throw new IllegalArgumentException("Truncated attestedCredentialData header");
            }
            byte[] aaguid = Arrays.copyOfRange(authData, offset, offset + 16);
            offset += 16;

            int credIdLen = Short.toUnsignedInt(ByteBuffer.wrap(authData, offset, 2).getShort());
            offset += 2;

            if (authData.length - offset < credIdLen) {
                throw new IllegalArgumentException(
                        "Truncated credentialId: expected " + credIdLen + " bytes, remaining " + (authData.length - offset));
            }
            byte[] credentialId = Arrays.copyOfRange(authData, offset, offset + credIdLen);
            offset += credIdLen;

            byte[] coseKeyBytes;
            if (flags.extensionDataIncluded()) {
                if (offset >= authData.length) {
                    throw new IllegalArgumentException("Missing COSE public key and extension CBOR data");
                }
                int coseEnd = skipCborItem(authData, offset);
                coseKeyBytes = Arrays.copyOfRange(authData, offset, coseEnd);
                offset = coseEnd;
            } else {
                coseKeyBytes = Arrays.copyOfRange(authData, offset, authData.length);
                offset = authData.length;
            }
            attested = Optional.of(new AttestedCredentialData(aaguid, credentialId, coseKeyBytes));
        }

        if (flags.extensionDataIncluded()) {
            if (offset >= authData.length) {
                throw new IllegalArgumentException("ED flag set but extension CBOR data is missing");
            }
            int extEnd = skipCborItem(authData, offset);
            if (extEnd != authData.length) {
                throw new IllegalArgumentException("Unexpected trailing bytes after CBOR extension data");
            }
            extensions = Optional.of(Arrays.copyOfRange(authData, offset, extEnd));
            offset = extEnd;
        } else if (offset != authData.length) {
            throw new IllegalArgumentException(
                    "Unexpected trailing bytes in AuthenticatorData: " + (authData.length - offset) + " extra bytes");
        }

        return new AuthenticatorData(rpIdHash, flags, signCount, attested, extensions);
    }

    /**
     * Minimal RFC 8949 definite-length CBOR item boundary scanner used to cleanly separate
     * COSE public key CBOR from trailing extension CBOR when both AT and ED flags are set.
     */
    private static int skipCborItem(byte[] data, int offset) {
        if (offset >= data.length) {
            throw new IllegalArgumentException("Truncated CBOR item at offset " + offset);
        }
        int initial = Byte.toUnsignedInt(data[offset]);
        int majorType = initial >>> 5;
        int additionalInfo = initial & 0x1F;
        int pos = offset + 1;

        if (additionalInfo == 31) {
            throw new IllegalArgumentException("Indefinite-length CBOR items are not supported in WebAuthn CTAP2 canonical CBOR");
        }

        long argument;
        if (additionalInfo < 24) {
            argument = additionalInfo;
        } else if (additionalInfo == 24) {
            ensureAvailable(data, pos, 1);
            argument = Byte.toUnsignedInt(data[pos]);
            pos += 1;
        } else if (additionalInfo == 25) {
            ensureAvailable(data, pos, 2);
            argument = Short.toUnsignedInt(ByteBuffer.wrap(data, pos, 2).getShort());
            pos += 2;
        } else if (additionalInfo == 26) {
            ensureAvailable(data, pos, 4);
            argument = Integer.toUnsignedLong(ByteBuffer.wrap(data, pos, 4).getInt());
            pos += 4;
        } else if (additionalInfo == 27) {
            ensureAvailable(data, pos, 8);
            argument = ByteBuffer.wrap(data, pos, 8).getLong();
            if (argument < 0) {
                throw new IllegalArgumentException("CBOR 64-bit length overflow");
            }
            pos += 8;
        } else {
            throw new IllegalArgumentException("Invalid CBOR additional info: " + additionalInfo);
        }

        return switch (majorType) {
            case 0, 1, 7 -> pos;
            case 2, 3 -> {
                if (argument > data.length - pos) {
                    throw new IllegalArgumentException("Truncated CBOR byte/text string");
                }
                yield pos + (int) argument;
            }
            case 4 -> {
                for (long i = 0; i < argument; i++) {
                    pos = skipCborItem(data, pos);
                }
                yield pos;
            }
            case 5 -> {
                for (long i = 0; i < argument; i++) {
                    pos = skipCborItem(data, pos); // key
                    pos = skipCborItem(data, pos); // value
                }
                yield pos;
            }
            case 6 -> skipCborItem(data, pos);
            default -> throw new IllegalArgumentException("Unknown CBOR major type: " + majorType);
        };
    }

    private static void ensureAvailable(byte[] data, int pos, int needed) {
        if (data.length - pos < needed) {
            throw new IllegalArgumentException("Truncated CBOR length header");
        }
    }
}
