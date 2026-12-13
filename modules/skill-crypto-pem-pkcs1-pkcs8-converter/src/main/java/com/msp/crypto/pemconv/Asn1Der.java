package com.msp.crypto.pemconv;

import java.io.ByteArrayOutputStream;
import java.util.Arrays;

/**
 * Minimal, strict ASN.1 DER encoder/decoder used for PKCS#1 and PKCS#8 key framing.
 */
final class Asn1Der {

    static final int TAG_INTEGER = 0x02;
    static final int TAG_BIT_STRING = 0x03;
    static final int TAG_OCTET_STRING = 0x04;
    static final int TAG_NULL = 0x05;
    static final int TAG_OID = 0x06;
    static final int TAG_SEQUENCE = 0x30;

    private Asn1Der() {
    }

    record DerElement(int tag, byte[] value, int nextOffset) {
    }

    static byte[] encodeTlv(int tag, byte[] content) {
        ByteArrayOutputStream out = new ByteArrayOutputStream(content.length + 6);
        out.write(tag);
        writeLength(out, content.length);
        out.writeBytes(content);
        return out.toByteArray();
    }

    static byte[] encodeSequence(byte[]... elements) {
        ByteArrayOutputStream body = new ByteArrayOutputStream();
        for (byte[] el : elements) {
            body.writeBytes(el);
        }
        return encodeTlv(TAG_SEQUENCE, body.toByteArray());
    }

    static byte[] encodeOctetString(byte[] data) {
        return encodeTlv(TAG_OCTET_STRING, data);
    }

    static byte[] encodeBitString(byte[] data) {
        byte[] prefixed = new byte[data.length + 1];
        prefixed[0] = 0x00; // 0 unused bits
        System.arraycopy(data, 0, prefixed, 1, data.length);
        return encodeTlv(TAG_BIT_STRING, prefixed);
    }

    static byte[] encodeZeroInteger() {
        return new byte[]{TAG_INTEGER, 0x01, 0x00};
    }

    static DerElement readTlv(byte[] data, int offset) {
        if (data == null || offset < 0 || offset >= data.length) {
            throw new IllegalArgumentException("Unexpected end of ASN.1 DER data at offset " + offset);
        }
        int tag = data[offset] & 0xFF;
        int pos = offset + 1;
        if (pos >= data.length) {
            throw new IllegalArgumentException("Truncated ASN.1 DER length");
        }
        int firstLenByte = data[pos++] & 0xFF;
        int length;
        if ((firstLenByte & 0x80) == 0) {
            length = firstLenByte;
        } else {
            int numBytes = firstLenByte & 0x7F;
            if (numBytes == 0) {
                throw new IllegalArgumentException("Indefinite-length ASN.1 encoding is not valid DER");
            }
            if (numBytes > 4 || pos + numBytes > data.length) {
                throw new IllegalArgumentException("Invalid ASN.1 DER length octets");
            }
            length = 0;
            for (int i = 0; i < numBytes; i++) {
                length = (length << 8) | (data[pos++] & 0xFF);
            }
            if (length < 128) {
                throw new IllegalArgumentException("Non-canonical ASN.1 DER length");
            }
        }
        if (length < 0 || pos + length > data.length) {
            throw new IllegalArgumentException("ASN.1 DER value exceeds buffer bounds");
        }
        byte[] value = Arrays.copyOfRange(data, pos, pos + length);
        return new DerElement(tag, value, pos + length);
    }

    static DerElement readSingleRoot(byte[] data, int expectedTag) {
        DerElement root = readTlv(data, 0);
        if (root.tag() != expectedTag) {
            throw new IllegalArgumentException(
                    "Expected ASN.1 tag 0x" + Integer.toHexString(expectedTag)
                            + " but found 0x" + Integer.toHexString(root.tag()));
        }
        if (root.nextOffset() != data.length) {
            throw new IllegalArgumentException("Trailing bytes found after ASN.1 DER structure");
        }
        return root;
    }

    private static void writeLength(ByteArrayOutputStream out, int length) {
        if (length < 128) {
            out.write(length);
        } else if (length <= 0xFF) {
            out.write(0x81);
            out.write(length);
        } else if (length <= 0xFFFF) {
            out.write(0x82);
            out.write((length >> 8) & 0xFF);
            out.write(length & 0xFF);
        } else if (length <= 0xFFFFFF) {
            out.write(0x83);
            out.write((length >> 16) & 0xFF);
            out.write((length >> 8) & 0xFF);
            out.write(length & 0xFF);
        } else {
            out.write(0x84);
            out.write((length >> 24) & 0xFF);
            out.write((length >> 16) & 0xFF);
            out.write((length >> 8) & 0xFF);
            out.write(length & 0xFF);
        }
    }
}
