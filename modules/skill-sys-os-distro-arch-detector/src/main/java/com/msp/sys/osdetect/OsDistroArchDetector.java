package com.msp.sys.osdetect;

import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;

/**
 * Pure Java OS family, normalized CPU architecture (x86_64, arm64, x86),
 * and Linux {@code /etc/os-release} parser.
 */
public final class OsDistroArchDetector {

    public enum OsFamily { WINDOWS, LINUX, MACOS, FREEBSD, UNKNOWN }

    public enum CpuArch { X86_64, ARM64, X86, ARM32, UNKNOWN }

    public record PlatformInfo(OsFamily osFamily, CpuArch cpuArch, String osName, String osVersion, String rawArch) {
        public String platformTag() {
            return osFamily.name().toLowerCase(Locale.ROOT) + "-" + cpuArch.name().toLowerCase(Locale.ROOT);
        }
    }

    private OsDistroArchDetector() {
    }

    public static PlatformInfo detectCurrent() {
        return classify(
                System.getProperty("os.name", ""),
                System.getProperty("os.version", ""),
                System.getProperty("os.arch", "")
        );
    }

    public static PlatformInfo classify(String osName, String osVersion, String osArch) {
        String nameLow = osName == null ? "" : osName.toLowerCase(Locale.ROOT);
        OsFamily family;
        if (nameLow.contains("win")) family = OsFamily.WINDOWS;
        else if (nameLow.contains("mac") || nameLow.contains("darwin")) family = OsFamily.MACOS;
        else if (nameLow.contains("nux") || nameLow.contains("linux")) family = OsFamily.LINUX;
        else if (nameLow.contains("freebsd")) family = OsFamily.FREEBSD;
        else family = OsFamily.UNKNOWN;

        String archLow = osArch == null ? "" : osArch.toLowerCase(Locale.ROOT).trim();
        CpuArch arch = switch (archLow) {
            case "amd64", "x86_64", "x64" -> CpuArch.X86_64;
            case "aarch64", "arm64" -> CpuArch.ARM64;
            case "x86", "i386", "i686" -> CpuArch.X86;
            case "arm", "armv7l" -> CpuArch.ARM32;
            default -> CpuArch.UNKNOWN;
        };
        return new PlatformInfo(family, arch, osName == null ? "" : osName, osVersion == null ? "" : osVersion, osArch == null ? "" : osArch);
    }

    public static Map<String, String> parseOsRelease(String content) {
        Map<String, String> out = new LinkedHashMap<>();
        if (content == null || content.isBlank()) return Map.of();
        for (String line : content.split("\\R")) {
            String trimmed = line.trim();
            if (trimmed.isEmpty() || trimmed.startsWith("#")) continue;
            int eq = trimmed.indexOf('=');
            if (eq <= 0) continue;
            String key = trimmed.substring(0, eq).trim();
            String val = trimmed.substring(eq + 1).trim();
            if ((val.startsWith("\"") && val.endsWith("\"")) || (val.startsWith("'") && val.endsWith("'"))) {
                if (val.length() >= 2) val = val.substring(1, val.length() - 1);
            }
            out.put(key, val);
        }
        return Map.copyOf(out);
    }
}
