package com.msp.http.wsframe;

import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;
import java.util.Objects;

/**
 * Pure Java RFC 6455 WebSocket Frame encoder/decoder.
 * Supports FIN bit, standard opcodes (continuation, text, binary, close, ping, pong),
 * 7-bit / 16-bit / 64-bit payload lengths, and 4-byte XOR client masking.
 */
public final class WebSocketFrameCodec {

    public static final int OPCODE_CONTINUATION = 0x0;
    public static final int OPCODE_TEXT = 0x1;
    public static final int OPCODE_BINARY = 0x2;
    public static final int OPCODE_CLOSE = 0x8;
    public static final int OPCODE_PING = 0x9;
    public static final int OPCODE_PONG = 0xA;

    public record WebSocketFrame(boolean fin, int opcode, boolean masked, byte[] maskKey, byte[] payload) {
        public WebSocketFrame {
            if (opcode < 0 || opcode > 0xF) {
                throw new IllegalArgumentException("opcode out of range: " + opcode);
            }
            if (masked) {
                if (maskKey == null || maskKey.length != 4) {
                    throw new IllegalArgumentException("masked frame requires 4-byte maskKey");
                }
                maskKey = maskKey.clone();
            } else {
                maskKey = null;
            }
            payload = payload == null ? new byte[0] : payload.clone();
        }

        public byte[] payload() {
            return payload.clone();
        }

        public byte[] maskKey() {
            return maskKey == null ? null : maskKey.clone();
        }

        public String payloadAsUtf8() {
            return new String(payload, StandardCharsets.UTF_8);
        }
    }

    private WebSocketFrameCodec() {
    }

    public static byte[] encode(WebSocketFrame frame) {
        Objects.requireNonNull(frame, "frame");
        byte[] payload = frame.payload();
        long len = payload.length;
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        int b0 = (frame.fin() ? 0x80 : 0x00) | (frame.opcode() & 0x0F);
        out.write(b0);

        int maskBit = frame.masked() ? 0x80 : 0x00;
        if (len <= 125) {
            out.write(maskBit | (int) len);
        } else if (len <= 0xFFFF) {
            out.write(maskBit | 126);
            out.write((int) ((len >>> 8) & 0xFF));
            out.write((int) (len & 0xFF));
        } else {
            out.write(maskBit | 127);
            for (int shift = 56; shift >= 0; shift -= 8) {
                out.write((int) ((len >>> shift) & 0xFF));
            }
        }

        if (frame.masked()) {
            byte[] key = frame.maskKey();
            out.write(key, 0, 4);
            for (int i = 0; i < payload.length; i++) {
                out.write((payload[i] ^ key[i & 3]) & 0xFF);
            }
        } else {
            out.write(payload, 0, payload.length);
        }
        return out.toByteArray();
    }

    public static WebSocketFrame decode(byte[] raw) {
        if (raw == null || raw.length < 2) {
            throw new IllegalArgumentException("WebSocket frame too short");
        }
        int pos = 0;
        int b0 = raw[pos++] & 0xFF;
        int b1 = raw[pos++] & 0xFF;
        boolean fin = (b0 & 0x80) != 0;
        int opcode = b0 & 0x0F;
        boolean masked = (b1 & 0x80) != 0;
        long len = b1 & 0x7F;

        if (len == 126) {
            if (raw.length < pos + 2) throw new IllegalArgumentException("Truncated 16-bit length");
            len = ((raw[pos++] & 0xFF) << 8) | (raw[pos++] & 0xFF);
        } else if (len == 127) {
            if (raw.length < pos + 8) throw new IllegalArgumentException("Truncated 64-bit length");
            len = 0;
            for (int i = 0; i < 8; i++) {
                len = (len << 8) | (raw[pos++] & 0xFF);
            }
            if (len < 0 || len > Integer.MAX_VALUE) {
                throw new IllegalArgumentException("Payload length exceeds supported limit");
            }
        }

        byte[] maskKey = null;
        if (masked) {
            if (raw.length < pos + 4) throw new IllegalArgumentException("Truncated mask key");
            maskKey = new byte[4];
            System.arraycopy(raw, pos, maskKey, 0, 4);
            pos += 4;
        }

        int payloadLen = (int) len;
        if (raw.length < pos + payloadLen) {
            throw new IllegalArgumentException("Truncated payload");
        }
        byte[] payload = new byte[payloadLen];
        if (masked) {
            for (int i = 0; i < payloadLen; i++) {
                payload[i] = (byte) (raw[pos + i] ^ maskKey[i & 3]);
            }
        } else {
            System.arraycopy(raw, pos, payload, 0, payloadLen);
        }
        return new WebSocketFrame(fin, opcode, masked, maskKey, payload);
    }
}
