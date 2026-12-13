package com.msp.crypto.csr;

import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;

/**
 * Package-private ASN.1 DER encoder/decoder for PKCS#10 CSR structures (RFC 2986).
 */
final class CsrAsn1Der {

    static final int TAG_INTEGER = 0x02;
    static final int TAG_BIT_STRING = 0x03;
    static final int TAG_OCTET_STRING = 0x04;
    static final int TAG_NULL = 0x05;
    static final int TAG_OID = 0x06;
    static final int TAG_UTF8_STRING = 0x0C;
    static final int TAG_PRINTABLE_STRING = 0x13;
    static final int TAG_SEQUENCE = 0x30;
    static final int TAG_SET = 0x31;
    static final int TAG_CONTEXT_0_CONSTRUCTED = 0xA0;
    static final int TAG_SAN_DNS = 0x82;
    static final int TAG_SAN_IP = 0x87;

    private CsrAsn1Der() {
    }

    record DerElement(int tag, byte[] rawTlv, byte[] value, int nextOffset) {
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

    static byte[] encodeSet(byte[]... elements) {
        ByteArrayOutputStream body = new ByteArrayOutputStream();
        for (byte[] el : elements) {
            body.writeBytes(el);
        }
        return encodeTlv(TAG_SET, body.toByteArray());
    }

    static byte[] encodeOid(byte[] oidBytes) {
        return encodeTlv(TAG_OID, oidBytes);
    }

    static byte[] encodeUtf8String(String value) {
        return encodeTlv(TAG_UTF8_STRING, value.getBytes(StandardCharsets.UTF_8));
    }

    static byte[] encodePrintableString(String value) {
        return encodeTlv(TAG_PRINTABLE_STRING, value.getBytes(StandardCharsets.US_ASCII));
    }

    static byte[] encodeBitString(byte[] bytes) {
        byte[] withUnusedBits = new byte[bytes.length + 1];
        withUnusedBits[0] = 0x00;
        System.arraycopy(bytes, 0, withUnusedBits, 1, bytes.length);
        return encodeTlv(TAG_BIT_STRING, withUnusedBits);
    }

    static byte[] encodeOctetString(byte[] bytes) {
        return encodeTlv(TAG_OCTET_STRING, bytes);
    }

    static byte[] encodeZeroInteger() {
        return new byte[]{TAG_INTEGER, 0x01, 0x00};
    }

    static byte[] encodeNull() {
        return new byte[]{TAG_NULL, 0x00};
    }

    static DerElement readTlv(byte[] data, int offset) {
        if (data == null || offset < 0 || offset >= data.length) {
            throw new IllegalArgumentException("Unexpected end of DER data at offset " + offset);
        }
        int start = offset;
        int tag = data[offset++] & 0xFF;
        if (offset >= data.length) {
            throw new IllegalArgumentException("Truncated DER length");
        }
        int firstLen = data[offset++] & 0xFF;
        int length;
        if ((firstLen & 0x80) == 0) {
            length = firstLen;
        } else {
            int numBytes = firstLen & 0x7F;
            if (numBytes == 0 || numBytes > 4 || offset + numBytes > data.length) {
                throw new IllegalArgumentException("Invalid DER length encoding");
            }
            length = 0;
            for (int i = 0; i < numBytes; i++) {
                length = (length << 8) | (data[offset++] & 0xFF);
            }
        }
        if (length < 0 || offset + length > data.length) {
            throw new IllegalArgumentException("DER value exceeds buffer bounds");
        }
        byte[] value = Arrays.copyOfRange(data, offset, offset + length);
        byte[] rawTlv = Arrays.copyOfRange(data, start, offset + length);
        return new DerElement(tag, rawTlv, value, offset + length);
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
