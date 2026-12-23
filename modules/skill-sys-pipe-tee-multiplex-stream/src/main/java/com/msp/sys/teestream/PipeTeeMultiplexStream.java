package com.msp.sys.teestream;

import java.io.*;
import java.util.*;

/**
 * Pure Java 21 tee/multiplex OutputStream mirroring bytes to N downstream sinks with byte counting.
 */
public final class PipeTeeMultiplexStream extends OutputStream {

    private final List<OutputStream> sinks;
    private long bytesWritten;

    public PipeTeeMultiplexStream(OutputStream... sinks) {
        if (sinks == null || sinks.length == 0) throw new IllegalArgumentException("At least one sink required");
        this.sinks = List.of(sinks);
    }

    @Override
    public void write(int b) throws IOException {
        for (OutputStream s : sinks) s.write(b);
        bytesWritten++;
    }

    @Override
    public void write(byte[] b, int off, int len) throws IOException {
        for (OutputStream s : sinks) s.write(b, off, len);
        bytesWritten += len;
    }

    @Override
    public void flush() throws IOException {
        for (OutputStream s : sinks) s.flush();
    }

    @Override
    public void close() throws IOException {
        IOException first = null;
        for (OutputStream s : sinks) {
            try { s.close(); } catch (IOException e) { if (first == null) first = e; }
        }
        if (first != null) throw first;
    }

    public long bytesWritten() { return bytesWritten; }

    public static long teeCopy(InputStream in, OutputStream... sinks) throws IOException {
        try (var tee = new PipeTeeMultiplexStream(sinks)) {
            in.transferTo(tee);
            tee.flush();
            return tee.bytesWritten();
        }
    }
}
