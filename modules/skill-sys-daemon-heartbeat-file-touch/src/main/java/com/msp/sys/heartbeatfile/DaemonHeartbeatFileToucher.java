package com.msp.sys.heartbeatfile;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.FileTime;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Objects;

/**
 * Writes and verifies liveness heartbeat files for Kubernetes {@code livenessProbe}
 * or daemon supervisor freshness checks.
 */
public final class DaemonHeartbeatFileToucher {

    private final Path heartbeatFile;
    private final Clock clock;

    public DaemonHeartbeatFileToucher(Path heartbeatFile, Clock clock) {
        this.heartbeatFile = Objects.requireNonNull(heartbeatFile, "heartbeatFile must not be null");
        this.clock = Objects.requireNonNull(clock, "clock must not be null");
    }

    public Instant touch() throws IOException {
        Instant now = clock.instant();
        Path parent = heartbeatFile.getParent();
        if (parent != null) {
            Files.createDirectories(parent);
        }
        Files.writeString(heartbeatFile, now.toString() + "\n", StandardCharsets.UTF_8);
        Files.setLastModifiedTime(heartbeatFile, FileTime.from(now));
        return now;
    }

    public boolean isHealthy(Duration maxAge) throws IOException {
        Objects.requireNonNull(maxAge, "maxAge must not be null");
        if (!Files.exists(heartbeatFile)) {
            return false;
        }
        Instant lastMod = Files.getLastModifiedTime(heartbeatFile).toInstant();
        Duration age = Duration.between(lastMod, clock.instant());
        return !age.isNegative() && age.compareTo(maxAge) <= 0;
    }
}
