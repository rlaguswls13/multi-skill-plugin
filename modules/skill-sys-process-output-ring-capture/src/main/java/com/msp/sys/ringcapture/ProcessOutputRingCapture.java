package com.msp.sys.ringcapture;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.util.Objects;

/**
 * Fixed-capacity circular byte buffer preventing OutOfMemoryError when capturing unbounded
 * child process stdout/stderr streams, retaining the most recent {@code capacity} bytes.
 */
public final class ProcessOutputRingCapture extends OutputStream {

    private final byte[] buffer;
    private int writePos = 0;
    private int stored = 0;
    private long totalWritten = 0;

    public ProcessOutputRingCapture(int capacityBytes) {
        if (capacityBytes <= 0) {
            throw new IllegalArgumentException("capacityBytes must be positive");
        }
        this.buffer = new byte[capacityBytes];
    }

    @Override
    public synchronized void write(int b) {
        buffer[writePos] = (byte) b;
        writePos = (writePos + 1) % buffer.length;
        if (stored < buffer.length) {
            stored++;
        }
        totalWritten++;
    }

    @Override
    public synchronized void write(byte[] b, int off, int len) {
        Objects.requireNonNull(b, "buffer cannot be null");
        for (int i = 0; i < len; i++) {
            write(b[off + i]);
        }
    }

    public void drain(InputStream in) throws IOException {
        Objects.requireNonNull(in, "in cannot be null");
        byte[] chunk = new byte[4096];
        int n;
        while ((n = in.read(chunk)) != -1) {
            write(chunk, 0, n);
        }
    }

    public synchronized byte[] snapshotBytes() {
        byte[] out = new byte[stored];
        if (stored == 0) {
            return out;
        }
        int start = (stored < buffer.length) ? 0 : writePos;
        int firstPart = Math.min(stored, buffer.length - start);
        System.arraycopy(buffer, start, out, 0, firstPart);
        if (firstPart < stored) {
            System.arraycopy(buffer, 0, out, firstPart, stored - firstPart);
        }
        return out;
    }

    public String snapshotUtf8() {
        return new String(snapshotBytes(), StandardCharsets.UTF_8);
    }

    public synchronized long totalBytesWritten() {
        return totalWritten;
    }

    public synchronized long truncatedBytes() {
        return Math.max(0L, totalWritten - stored);
    }

    public synchronized boolean wasTruncated() {
        return totalWritten > buffer.length;
    }
}
