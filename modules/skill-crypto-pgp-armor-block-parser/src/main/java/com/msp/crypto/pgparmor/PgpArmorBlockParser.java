package com.msp.crypto.pgparmor;

import java.util.Base64;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;

/**
 * Pure Java 21 RFC 4880 ASCII Armor (PGP/PEM) block parser, encoder, and CRC-24 verifier.
 */
public final class PgpArmorBlockParser {

    private static final int CRC24_INIT = 0xB704CE;
    private static final int CRC24_POLY = 0x1864CFB;

    public record ArmorBlock(String label, Map<String, String> headers, byte[] payload, Integer crc24, boolean crcValid) {
    }

    private PgpArmorBlockParser() {
    }

    public static int computeCrc24(byte[] data) {
        Objects.requireNonNull(data, "data must not be null");
        int crc = CRC24_INIT;
        for (byte b : data) {
            crc ^= (b & 0xFF) << 16;
            for (int i = 0; i < 8; i++) {
                crc <<= 1;
                if ((crc & 0x1000000) != 0) {
                    crc ^= CRC24_POLY;
                }
            }
        }
        return crc & 0xFFFFFF;
    }

    public static String encode(String label, Map<String, String> headers, byte[] payload, boolean includeCrc24) {
        Objects.requireNonNull(label, "label must not be null");
        Objects.requireNonNull(payload, "payload must not be null");
        StringBuilder sb = new StringBuilder();
        sb.append("-----BEGIN ").append(label).append("-----\n");
        if (headers != null) {
            headers.forEach((k, v) -> sb.append(k).append(": ").append(v).append('\n'));
        }
        sb.append('\n');
        String b64 = Base64.getEncoder().encodeToString(payload);
        for (int i = 0; i < b64.length(); i += 64) {
            sb.append(b64, i, Math.min(i + 64, b64.length())).append('\n');
        }
        if (includeCrc24) {
            int crc = computeCrc24(payload);
            byte[] crcBytes = new byte[]{(byte) (crc >>> 16), (byte) (crc >>> 8), (byte) crc};
            sb.append('=').append(Base64.getEncoder().encodeToString(crcBytes)).append('\n');
        }
        sb.append("-----END ").append(label).append("-----\n");
        return sb.toString();
    }

    public static ArmorBlock parse(String armorText) {
        Objects.requireNonNull(armorText, "armorText must not be null");
        String[] lines = armorText.replace("\r\n", "\n").replace("\r", "\n").split("\n");
        String label = null;
        Map<String, String> headers = new LinkedHashMap<>();
        StringBuilder body = new StringBuilder();
        Integer crc24 = null;
        boolean inHeaders = true;
        boolean ended = false;

        for (String raw : lines) {
            String line = raw.trim();
            if (label == null) {
                if (line.startsWith("-----BEGIN ") && line.endsWith("-----")) {
                    label = line.substring("-----BEGIN ".length(), line.length() - "-----".length());
                }
                continue;
            }
            if (line.equals("-----END " + label + "-----")) {
                ended = true;
                break;
            }
            if (inHeaders) {
                if (line.isEmpty()) {
                    inHeaders = false;
                    continue;
                }
                int colon = line.indexOf(':');
                if (colon > 0) {
                    headers.put(line.substring(0, colon).trim(), line.substring(colon + 1).trim());
                } else {
                    // PEM block without blank line separating headers
                    inHeaders = false;
                    body.append(line);
                }
            } else if (line.startsWith("=")) {
                byte[] cb = Base64.getDecoder().decode(line.substring(1));
                if (cb.length != 3) {
                    throw new IllegalArgumentException("Invalid CRC-24 length: " + cb.length);
                }
                crc24 = ((cb[0] & 0xFF) << 16) | ((cb[1] & 0xFF) << 8) | (cb[2] & 0xFF);
            } else if (!line.isEmpty()) {
                body.append(line);
            }
        }
        if (label == null || !ended) {
            throw new IllegalArgumentException("Malformed ASCII Armor block");
        }
        byte[] payload = Base64.getDecoder().decode(body.toString());
        boolean crcValid = crc24 == null || computeCrc24(payload) == crc24;
        return new ArmorBlock(label, Collections.unmodifiableMap(headers), payload, crc24, crcValid);
    }
}
