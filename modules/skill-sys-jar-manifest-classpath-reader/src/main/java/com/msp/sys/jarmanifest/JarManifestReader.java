package com.msp.sys.jarmanifest;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.jar.Attributes;
import java.util.jar.JarFile;
import java.util.jar.Manifest;

/**
 * Reads JAR {@code META-INF/MANIFEST.MF} main attributes, implementation version metadata,
 * and parsed {@code Class-Path} entries from streams or JAR files.
 */
public final class JarManifestReader {

    public record ManifestInfo(
            String mainClass,
            String implementationTitle,
            String implementationVersion,
            List<String> classPathEntries,
            Map<String, String> allAttributes) {
        public ManifestInfo {
            classPathEntries = List.copyOf(classPathEntries);
            allAttributes = Map.copyOf(allAttributes);
        }
    }

    private JarManifestReader() {}

    public static ManifestInfo readFromJar(Path jarPath) throws IOException {
        Objects.requireNonNull(jarPath, "jarPath");
        try (JarFile jf = new JarFile(jarPath.toFile())) {
            Manifest mf = jf.getManifest();
            return mf == null ? empty() : fromManifest(mf);
        }
    }

    public static ManifestInfo readFromStream(InputStream in) throws IOException {
        Objects.requireNonNull(in, "in");
        return fromManifest(new Manifest(in));
    }

    public static ManifestInfo readFromString(String manifestText) throws IOException {
        Objects.requireNonNull(manifestText, "manifestText");
        return readFromStream(new ByteArrayInputStream(manifestText.getBytes(StandardCharsets.UTF_8)));
    }

    private static ManifestInfo fromManifest(Manifest mf) {
        Attributes main = mf.getMainAttributes();
        Map<String, String> all = new LinkedHashMap<>();
        main.forEach((k, v) -> all.put(String.valueOf(k), String.valueOf(v)));
        String cp = main.getValue(Attributes.Name.CLASS_PATH);
        List<String> entries = (cp == null || cp.isBlank())
                ? List.of()
                : Arrays.stream(cp.trim().split("\\s+")).filter(s -> !s.isEmpty()).toList();
        return new ManifestInfo(
                main.getValue(Attributes.Name.MAIN_CLASS),
                main.getValue(Attributes.Name.IMPLEMENTATION_TITLE),
                main.getValue(Attributes.Name.IMPLEMENTATION_VERSION),
                entries,
                all
        );
    }

    private static ManifestInfo empty() {
        return new ManifestInfo(null, null, null, List.of(), Map.of());
    }
}
