package com.msp.sys.envsecret;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;

/**
 * Pure Java 21 Docker/Kubernetes *_FILE secret resolver (prefers KEY_FILE mounted secret over KEY env var).
 */
public final class EnvSecretFileResolver {

    private final Map<String, String> env;

    public EnvSecretFileResolver(Map<String, String> env) {
        this.env = env == null ? Map.of() : Map.copyOf(env);
    }

    public Optional<String> resolve(String key) throws IOException {
        String fileKey = key + "_FILE";
        String pathStr = env.get(fileKey);
        if (pathStr != null && !pathStr.isBlank()) {
            Path p = Path.of(pathStr.trim());
            if (!Files.isRegularFile(p)) {
                throw new NoSuchFileException("Secret file referenced by " + fileKey + " does not exist: " + p);
            }
            return Optional.of(Files.readString(p, StandardCharsets.UTF_8).stripTrailing());
        }
        String direct = env.get(key);
        return (direct != null && !direct.isEmpty()) ? Optional.of(direct) : Optional.empty();
    }

    public String resolveRequired(String key) throws IOException {
        return resolve(key).orElseThrow(() -> new IllegalStateException("Missing required secret: " + key));
    }
}
