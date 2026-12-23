package com.msp.sys.reloadtrig;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.Arrays;
import java.util.List;
import java.util.Objects;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.Consumer;

/**
 * Detects actual content changes (via SHA-256 digest) on a watched configuration file
 * and triggers registered reload listeners without spurious reloads on mtime-only touches.
 */
public final class FileChangeReloadTrigger {

    private final Path filePath;
    private final List<Consumer<byte[]>> listeners = new CopyOnWriteArrayList<>();
    private byte[] lastHash;

    public FileChangeReloadTrigger(Path filePath) {
        this.filePath = Objects.requireNonNull(filePath, "filePath must not be null");
    }

    public FileChangeReloadTrigger onReload(Consumer<byte[]> listener) {
        listeners.add(Objects.requireNonNull(listener, "listener must not be null"));
        return this;
    }

    public synchronized boolean pollAndTriggerIfChanged() throws IOException {
        if (!Files.exists(filePath)) {
            return false;
        }
        byte[] content = Files.readAllBytes(filePath);
        byte[] hash = sha256(content);
        if (lastHash != null && Arrays.equals(lastHash, hash)) {
            return false;
        }
        lastHash = hash;
        for (Consumer<byte[]> listener : listeners) {
            listener.accept(content.clone());
        }
        return true;
    }

    private static byte[] sha256(byte[] data) {
        try {
            return MessageDigest.getInstance("SHA-256").digest(data);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }
}
