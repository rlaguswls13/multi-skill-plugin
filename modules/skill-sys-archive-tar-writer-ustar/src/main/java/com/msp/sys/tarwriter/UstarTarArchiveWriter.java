package com.msp.sys.tarwriter;

import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.*;

/**
 * Pure Java 21 POSIX USTAR TAR archive writer and header verifier (512-byte blocks, octal checksum, EOF markers).
 */
public final class UstarTarArchiveWriter {

    public record TarEntry(String name, byte[] content, int mode) {}

    private UstarTarArchiveWriter() {}

    public static byte[] writeArchive(List<TarEntry> entries) throws IOException {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        for (TarEntry e : entries) {
            writeEntry(out, e);
        }
        out.write(new byte[1024]);
        return out.toByteArray();
    }

    public static List<TarEntry> readArchive(byte[] tarBytes) {
        if (tarBytes == null || tarBytes.length % 512 != 0) {
            throw new IllegalArgumentException("TAR archive must be a multiple of 512 bytes");
        }
        List<TarEntry> entries = new ArrayList<>();
        int off = 0;
        while (off + 512 <= tarBytes.length) {
            if (isAllZero(tarBytes, off, 512)) break;
            String name = readNullTerminated(tarBytes, off, 100);
            int mode = (int) parseOctal(tarBytes, off + 100, 8);
            int size = (int) parseOctal(tarBytes, off + 124, 12);
            int storedChk = (int) parseOctal(tarBytes, off + 148, 8);
            int calcChk = computeChecksum(tarBytes, off);
            if (storedChk != calcChk) throw new IllegalArgumentException("Invalid TAR header checksum for " + name);
            off += 512;
            byte[] content = Arrays.copyOfRange(tarBytes, off, off + size);
            entries.add(new TarEntry(name, content, mode));
            off += ((size + 511) / 512) * 512;
        }
        return entries;
    }

    private static void writeEntry(OutputStream out, TarEntry entry) throws IOException {
        byte[] header = new byte[512];
        byte[] nameBytes = entry.name().getBytes(StandardCharsets.UTF_8);
        if (nameBytes.length > 100) throw new IllegalArgumentException("USTAR name > 100 bytes: " + entry.name());
        System.arraycopy(nameBytes, 0, header, 0, nameBytes.length);
        writeOctal(header, 100, 8, entry.mode());
        writeOctal(header, 108, 8, 0);
        writeOctal(header, 116, 8, 0);
        writeOctal(header, 124, 12, entry.content().length);
        writeOctal(header, 136, 12, 0);
        Arrays.fill(header, 148, 156, (byte) ' ');
        header[156] = '0';
        System.arraycopy("ustar\0".getBytes(StandardCharsets.US_ASCII), 0, header, 257, 6);
        header[263] = '0'; header[264] = '0';

        int chk = computeChecksum(header, 0);
        writeOctal(header, 148, 7, chk);
        header[155] = ' ';

        out.write(header);
        out.write(entry.content());
        int pad = (512 - (entry.content().length % 512)) % 512;
        if (pad > 0) out.write(new byte[pad]);
    }

    private static int computeChecksum(byte[] buf, int off) {
        int sum = 0;
        for (int i = 0; i < 512; i++) {
            sum += (i >= 148 && i < 156) ? ' ' : (buf[off + i] & 0xFF);
        }
        return sum;
    }

    private static void writeOctal(byte[] dst, int off, int len, long val) {
        String oct = String.format("%0" + (len - 1) + "o", val);
        for (int i = 0; i < len - 1; i++) dst[off + i] = (byte) oct.charAt(i);
        dst[off + len - 1] = 0;
    }

    private static long parseOctal(byte[] src, int off, int len) {
        String s = readNullTerminated(src, off, len).trim();
        return s.isEmpty() ? 0L : Long.parseLong(s, 8);
    }

    private static String readNullTerminated(byte[] src, int off, int len) {
        int end = off;
        while (end < off + len && src[end] != 0) end++;
        return new String(src, off, end - off, StandardCharsets.UTF_8);
    }

    private static boolean isAllZero(byte[] src, int off, int len) {
        for (int i = 0; i < len; i++) if (src[off + i] != 0) return false;
        return true;
    }
}
