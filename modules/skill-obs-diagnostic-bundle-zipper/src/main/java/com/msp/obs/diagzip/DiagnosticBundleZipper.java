package com.msp.obs.diagzip;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.lang.management.ManagementFactory;
import java.lang.management.ThreadInfo;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;
import java.util.zip.ZipOutputStream;

/**
 * Pure Java 21 diagnostic bundle zipper combining thread dump, JVM metrics, and masked config into a ZIP byte[].
 */
public final class DiagnosticBundleZipper {

    private static final List<String> SENSITIVE_TOKENS = List.of("SECRET", "PASSWORD", "TOKEN", "KEY", "CREDENTIAL");

    private DiagnosticBundleZipper() {
    }

    public static byte[] createBundle(Map<String, String> config, Map<String, String> extraFiles) {
        Objects.requireNonNull(config, "config must not be null");
        Map<String, String> entries = new LinkedHashMap<>();
        entries.put("threads.txt", captureThreadDump());
        entries.put("jvm-metrics.txt", captureJvmMetrics());
        entries.put("config-sanitized.properties", formatMaskedConfig(config));
        if (extraFiles != null) {
            entries.putAll(extraFiles);
        }
        try (ByteArrayOutputStream baos = new ByteArrayOutputStream();
             ZipOutputStream zos = new ZipOutputStream(baos, StandardCharsets.UTF_8)) {
            for (Map.Entry<String, String> e : entries.entrySet()) {
                zos.putNextEntry(new ZipEntry(e.getKey()));
                zos.write(e.getValue().getBytes(StandardCharsets.UTF_8));
                zos.closeEntry();
            }
            zos.finish();
            return baos.toByteArray();
        } catch (IOException ex) {
            throw new IllegalStateException("Failed to build diagnostic ZIP bundle", ex);
        }
    }

    public static List<String> listEntries(byte[] zipBytes) {
        List<String> names = new ArrayList<>();
        try (ZipInputStream zis = new ZipInputStream(new ByteArrayInputStream(zipBytes), StandardCharsets.UTF_8)) {
            ZipEntry entry;
            while ((entry = zis.getNextEntry()) != null) {
                names.add(entry.getName());
            }
        } catch (IOException ex) {
            throw new IllegalArgumentException("Invalid ZIP bytes", ex);
        }
        return List.copyOf(names);
    }

    public static String readEntry(byte[] zipBytes, String entryName) {
        try (ZipInputStream zis = new ZipInputStream(new ByteArrayInputStream(zipBytes), StandardCharsets.UTF_8)) {
            ZipEntry entry;
            while ((entry = zis.getNextEntry()) != null) {
                if (entry.getName().equals(entryName)) {
                    return new String(zis.readAllBytes(), StandardCharsets.UTF_8);
                }
            }
        } catch (IOException ex) {
            throw new IllegalArgumentException("Invalid ZIP bytes", ex);
        }
        return null;
    }

    private static String captureThreadDump() {
        StringBuilder sb = new StringBuilder();
        ThreadInfo[] infos = ManagementFactory.getThreadMXBean().dumpAllThreads(false, false);
        for (ThreadInfo ti : infos) {
            sb.append('"').append(ti.getThreadName()).append("\" state=").append(ti.getThreadState()).append('\n');
        }
        return sb.toString();
    }

    private static String captureJvmMetrics() {
        Runtime rt = Runtime.getRuntime();
        return "processors=" + rt.availableProcessors() + "\n"
                + "totalMemory=" + rt.totalMemory() + "\n"
                + "freeMemory=" + rt.freeMemory() + "\n"
                + "maxMemory=" + rt.maxMemory() + "\n";
    }

    private static String formatMaskedConfig(Map<String, String> config) {
        StringBuilder sb = new StringBuilder();
        for (Map.Entry<String, String> e : config.entrySet()) {
            String upper = e.getKey().toUpperCase(Locale.ROOT);
            boolean secret = SENSITIVE_TOKENS.stream().anyMatch(upper::contains);
            sb.append(e.getKey()).append('=').append(secret ? "***MASKED***" : e.getValue()).append('\n');
        }
        return sb.toString();
    }
}
