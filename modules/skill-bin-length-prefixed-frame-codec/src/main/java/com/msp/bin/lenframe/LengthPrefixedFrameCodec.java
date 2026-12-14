package com.msp.bin.lenframe;

import java.io.ByteArrayOutputStream;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/**
 * Encodes and decodes 2-byte ({@code uint16}) or 4-byte ({@code int32}) Big-Endian
 * length-prefixed binary frames with configurable max frame size protection.
 */
public final class LengthPrefixedFrameCodec {

    private final int headerBytes;
    private final int maxFrameSize;

    public LengthPrefixedFrameCodec(int headerBytes, int maxFrameSize) {
        if (headerBytes != 2 && headerBytes != 4) {
            throw new IllegalArgumentException("headerBytes must be 2 or 4");
        }
        if (maxFrameSize <= 0) throw new IllegalArgumentException("maxFrameSize must be positive");
        this.headerBytes = headerBytes;
        this.maxFrameSize = maxFrameSize;
    }

    public byte[] encode(byte[] payload) {
        Objects.requireNonNull(payload, "payload");
        if (payload.length > maxFrameSize) {
            throw new IllegalArgumentException("Payload exceeds maxFrameSize: " + payload.length);
        }
        if (headerBytes == 2 && payload.length > 0xFFFF) {
            throw new IllegalArgumentException("Payload exceeds 2-byte unsigned length");
        }
        byte[] out = new byte[headerBytes + payload.length];
        if (headerBytes == 2) {
            out[0] = (byte) ((payload.length >> 8) & 0xff);
            out[1] = (byte) (payload.length & 0xff);
        } else {
            out[0] = (byte) ((payload.length >> 24) & 0xff);
            out[1] = (byte) ((payload.length >> 16) & 0xff);
            out[2] = (byte) ((payload.length >> 8) & 0xff);
            out[3] = (byte) (payload.length & 0xff);
        }
        System.arraycopy(payload, 0, out, headerBytes, payload.length);
        return out;
    }

    public byte[] encodeAll(List<byte[]> payloads) {
        Objects.requireNonNull(payloads, "payloads");
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        for (byte[] p : payloads) out.writeBytes(encode(p));
        return out.toByteArray();
    }

    public List<byte[]> decodeAll(byte[] stream) {
        Objects.requireNonNull(stream, "stream");
        List<byte[]> frames = new ArrayList<>();
        int pos = 0;
        while (pos < stream.length) {
            if (pos + headerBytes > stream.length) {
                throw new IllegalArgumentException("Truncated length header at " + pos);
            }
            int len = headerBytes == 2
                    ? ((stream[pos] & 0xff) << 8) | (stream[pos + 1] & 0xff)
                    : ((stream[pos] & 0xff) << 24) | ((stream[pos + 1] & 0xff) << 16)
                            | ((stream[pos + 2] & 0xff) << 8) | (stream[pos + 3] & 0xff);
            pos += headerBytes;
            if (len < 0 || len > maxFrameSize) {
                throw new IllegalArgumentException("Invalid or oversized frame length: " + len);
            }
            if (pos + len > stream.length) {
                throw new IllegalArgumentException("Truncated frame body at " + pos);
            }
            byte[] body = new byte[len];
            System.arraycopy(stream, pos, body, 0, len);
            frames.add(body);
            pos += len;
        }
        return frames;
    }
}
