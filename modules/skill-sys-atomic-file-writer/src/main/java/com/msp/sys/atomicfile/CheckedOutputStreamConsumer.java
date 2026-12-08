package com.msp.sys.atomicfile;

import java.io.IOException;
import java.io.OutputStream;

/**
 * Functional interface for streaming content into an atomic temporary file.
 */
@FunctionalInterface
public interface CheckedOutputStreamConsumer {
    void accept(OutputStream out) throws IOException;
}
