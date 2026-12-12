package com.msp.sys.filelock;

import java.io.IOException;
import java.nio.file.Path;

/**
 * Thrown when an advisory file lock cannot be acquired due to contention or timeout.
 */
public class FileLockConflictException extends IOException {

    private final Path lockFile;

    public FileLockConflictException(Path lockFile, String message) {
        super(message);
        this.lockFile = lockFile;
    }

    public FileLockConflictException(Path lockFile, String message, Throwable cause) {
        super(message, cause);
        this.lockFile = lockFile;
    }

    public Path lockFile() {
        return lockFile;
    }
}
