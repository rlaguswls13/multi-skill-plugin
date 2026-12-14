package com.msp.bin.slip;

import java.io.ByteArrayOutputStream;
import java.util.Objects;

/**
 * Pure Java 21 RFC 1055 SLIP (Serial Line IP) frame encoder and decoder using
 * {@code END (0xC0)}, {@code ESC (0xDB)}, {@code ESC_END (0xDC)}, and {@code ESC_ESC (0xDD)}.
 */
public final class SlipFrameCodec {

    public static final byte END = (byte) 0xC0;
    public static final byte ESC = (byte) 0xDB;
    public static final byte ESC_END = (byte) 0xDC;
    public static final byte ESC_ESC = (byte) 0xDD;

    private SlipFrameCodec() {}

    public static byte[] encode(byte[] payload) {
        Objects.requireNonNull(payload, "payload");
        ByteArrayOutputStream out = new ByteArrayOutputStream(payload.length + 4);
        out.write(END);
        for (byte b : payload) {
            if (b == END) {
                out.write(ESC);
                out.write(ESC_END);
            } else if (b == ESC) {
                out.write(ESC);
                out.write(ESC_ESC);
            } else {
                out.write(b);
            }
        }
        out.write(END);
        return out.toByteArray();
    }

    public static byte[] decode(byte[] frame) {
        Objects.requireNonNull(frame, "frame");
        ByteArrayOutputStream out = new ByteArrayOutputStream(frame.length);
        boolean inEscape = false;
        for (byte b : frame) {
            if (inEscape) {
                if (b == ESC_END) out.write(END);
                else if (b == ESC_ESC) out.write(ESC);
                else throw new IllegalArgumentException("Invalid SLIP escape byte: 0x" + Integer.toHexString(b & 0xff));
                inEscape = false;
            } else if (b == ESC) {
                inEscape = true;
            } else if (b == END) {
                if (out.size() > 0) return out.toByteArray();
            } else {
                out.write(b);
            }
        }
        if (inEscape) throw new IllegalArgumentException("Trailing SLIP ESC byte");
        return out.toByteArray();
    }
}
