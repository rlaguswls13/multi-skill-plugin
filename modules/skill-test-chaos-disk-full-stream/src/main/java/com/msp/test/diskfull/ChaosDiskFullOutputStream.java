package com.msp.test.diskfull;

import java.io.FilterOutputStream;
import java.io.IOException;
import java.io.OutputStream;
import java.util.Objects;

/**
 * Chaos testing OutputStream wrapper simulating ENOSPC (disk full) after a configurable byte quota.
 */
public final class ChaosDiskFullOutputStream extends FilterOutputStream {

    private final long maxBytes;
    private long writtenBytes = 0;

    public ChaosDiskFullOutputStream(OutputStream out, long maxBytes) {
        super(Objects.requireNonNull(out, "out must not be null"));
        if (maxBytes < 0) {
            throw new IllegalArgumentException("maxBytes must be >= 0");
        }
        this.maxBytes = maxBytes;
    }

    @Override
    public void write(int b) throws IOException {
        if (writtenBytes + 1 > maxBytes) {
            throw new IOException("No space left on device (ENOSPC) after " + writtenBytes + " bytes");
        }
        out.write(b);
        writtenBytes++;
    }

    @Override
    public void write(byte[] b, int off, int len) throws IOException {
        if (writtenBytes + len > maxBytes) {
            throw new IOException("No space left on device (ENOSPC) after " + writtenBytes + " bytes");
        }
        out.write(b, off, len);
        writtenBytes += len;
    }

    public long writtenBytes() {
        return writtenBytes;
    }
}
