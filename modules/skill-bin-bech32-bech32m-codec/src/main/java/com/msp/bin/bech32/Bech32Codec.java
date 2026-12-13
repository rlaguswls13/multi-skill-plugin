package com.msp.bin.bech32;

import java.io.ByteArrayOutputStream;
import java.util.Arrays;
import java.util.Locale;
import java.util.Objects;

/**
 * Pure Java 21 BIP-173 (Bech32) and BIP-350 (Bech32m) error-detecting address codec.
 * <ul>
 *     <li>Exact BIP-173/350 polymod checksum encoding &amp; verification</li>
 *     <li>Strict HRP validation, length limits, and mixed-case rejection</li>
 *     <li>General 8-to-5 and 5-to-8 bit group conversion ({@link #convertBits})</li>
 *     <li>SegWit v0 (Bech32) and v1..v16 / Taproot (Bech32m) address encoder &amp; decoder</li>
 * </ul>
 */
public final class Bech32Codec {

    private static final String CHARSET = "qpzry9x8gf2tvdw0s3jn54khce6mua7l";
    private static final int[] CHARSET_REV = new int[128];
    private static final int[] GENERATORS = {0x3b6a57b2, 0x26508e6d, 0x1ea119fa, 0x3d4233dd, 0x2a1462b3};

    private static final int BECH32_CONST = 1;
    private static final int BECH32M_CONST = 0x2bc830a3;
    private static final int MAX_BECH32_LENGTH = 90;

    static {
        Arrays.fill(CHARSET_REV, -1);
        for (int i = 0; i < CHARSET.length(); i++) {
            CHARSET_REV[CHARSET.charAt(i)] = i;
        }
    }

    private Bech32Codec() {
    }

    /**
     * Checksum encoding variant per BIP-173 and BIP-350.
     */
    public enum Encoding {
        BECH32(BECH32_CONST),
        BECH32M(BECH32M_CONST);

        final int checksumConstant;

        Encoding(int checksumConstant) {
            this.checksumConstant = checksumConstant;
        }
    }

    /**
     * Result of decoding a Bech32 or Bech32m string into its HRP, 5-bit data payload, and detected encoding.
     */
    public record Decoded(String hrp, byte[] data5Bit, Encoding encoding) {
        public Decoded {
            Objects.requireNonNull(hrp, "hrp must not be null");
            Objects.requireNonNull(data5Bit, "data5Bit must not be null");
            Objects.requireNonNull(encoding, "encoding must not be null");
            data5Bit = data5Bit.clone();
        }

        @Override
        public byte[] data5Bit() {
            return data5Bit.clone();
        }
    }

    /**
     * Result of decoding a SegWit Bech32/Bech32m address.
     */
    public record SegWitAddress(String hrp, int witnessVersion, byte[] witnessProgram, Encoding encoding) {
        public SegWitAddress {
            Objects.requireNonNull(hrp, "hrp must not be null");
            Objects.requireNonNull(witnessProgram, "witnessProgram must not be null");
            Objects.requireNonNull(encoding, "encoding must not be null");
            witnessProgram = witnessProgram.clone();
        }

        @Override
        public byte[] witnessProgram() {
            return witnessProgram.clone();
        }
    }

    // -------------------------------------------------------------------------
    // Core Bech32 / Bech32m Encode & Decode (5-bit data)
    // -------------------------------------------------------------------------

    /**
     * Encodes an HRP and 5-bit data array (each byte in {@code 0..31}) using the specified {@link Encoding}.
     */
    public static String encode(String hrp, byte[] data5Bit, Encoding encoding) {
        Objects.requireNonNull(hrp, "hrp must not be null");
        Objects.requireNonNull(data5Bit, "data5Bit must not be null");
        Objects.requireNonNull(encoding, "encoding must not be null");

        String lowerHrp = validateAndNormalizeHrp(hrp);
        if (lowerHrp.length() + 1 + data5Bit.length + 6 > MAX_BECH32_LENGTH) {
            throw new IllegalArgumentException("Encoded Bech32 string would exceed 90-character limit");
        }
        for (byte b : data5Bit) {
            if ((b & 0xFF) >= 32) {
                throw new IllegalArgumentException("Data value out of 5-bit range (0..31): " + (b & 0xFF));
            }
        }

        byte[] checksum = createChecksum(lowerHrp, data5Bit, encoding.checksumConstant);
        StringBuilder sb = new StringBuilder(lowerHrp.length() + 1 + data5Bit.length + 6);
        sb.append(lowerHrp).append('1');
        for (byte b : data5Bit) {
            sb.append(CHARSET.charAt(b & 0x1F));
        }
        for (byte c : checksum) {
            sb.append(CHARSET.charAt(c & 0x1F));
        }
        return sb.toString();
    }

    /**
     * Decodes a Bech32 or Bech32m string, strictly enforcing BIP-173/350 rules (length, HRP, mixed-case, checksum).
     */
    public static Decoded decode(String bech32) {
        Objects.requireNonNull(bech32, "bech32 must not be null");
        if (bech32.length() < 8 || bech32.length() > MAX_BECH32_LENGTH) {
            throw new IllegalArgumentException("Invalid Bech32 length: " + bech32.length());
        }

        boolean hasLower = false;
        boolean hasUpper = false;
        for (int i = 0; i < bech32.length(); i++) {
            char ch = bech32.charAt(i);
            if (ch < 33 || ch > 126) {
                throw new IllegalArgumentException("Bech32 character out of printable ASCII [33..126]: " + (int) ch);
            }
            if (ch >= 'a' && ch <= 'z') {
                hasLower = true;
            } else if (ch >= 'A' && ch <= 'Z') {
                hasUpper = true;
            }
        }
        if (hasLower && hasUpper) {
            throw new IllegalArgumentException("Mixed-case Bech32 string is strictly forbidden");
        }

        String lower = bech32.toLowerCase(Locale.ROOT);
        int sep = lower.lastIndexOf('1');
        if (sep < 1) {
            throw new IllegalArgumentException("Missing or empty HRP before separator '1'");
        }
        if (lower.length() - sep - 1 < 6) {
            throw new IllegalArgumentException("Data + checksum part after '1' must be at least 6 characters");
        }

        String hrp = lower.substring(0, sep);
        int dataPartLen = lower.length() - sep - 1;
        byte[] values = new byte[dataPartLen];
        for (int i = 0; i < dataPartLen; i++) {
            char ch = lower.charAt(sep + 1 + i);
            int rev = (ch < 128) ? CHARSET_REV[ch] : -1;
            if (rev < 0) {
                throw new IllegalArgumentException("Invalid Bech32 data character: '" + ch + "'");
            }
            values[i] = (byte) rev;
        }

        int residue = polymod(concat(hrpExpand(hrp), values));
        Encoding encoding;
        if (residue == BECH32_CONST) {
            encoding = Encoding.BECH32;
        } else if (residue == BECH32M_CONST) {
            encoding = Encoding.BECH32M;
        } else {
            throw new IllegalArgumentException("Invalid Bech32/Bech32m checksum");
        }

        byte[] payload5Bit = Arrays.copyOf(values, values.length - 6);
        return new Decoded(hrp, payload5Bit, encoding);
    }

    // -------------------------------------------------------------------------
    // Bit Conversion & Convenience 8-bit Payload Helpers
    // -------------------------------------------------------------------------

    /**
     * Converts bit-packed groups between {@code fromBits} and {@code toBits} (e.g., 8-to-5 or 5-to-8)
     * per BIP-173 rules, validating zero padding when {@code pad} is {@code false}.
     */
    public static byte[] convertBits(byte[] data, int fromBits, int toBits, boolean pad) {
        Objects.requireNonNull(data, "data must not be null");
        if (fromBits <= 0 || fromBits > 8 || toBits <= 0 || toBits > 8) {
            throw new IllegalArgumentException("fromBits and toBits must be in [1, 8]");
        }
        int acc = 0;
        int bits = 0;
        int maxv = (1 << toBits) - 1;
        int maxAcc = (1 << (fromBits + toBits - 1)) - 1;
        ByteArrayOutputStream out = new ByteArrayOutputStream((data.length * fromBits) / toBits + 1);

        for (byte b : data) {
            int value = b & 0xFF;
            if ((value >>> fromBits) != 0) {
                throw new IllegalArgumentException("Input value exceeds " + fromBits + "-bit width: " + value);
            }
            acc = ((acc << fromBits) | value) & maxAcc;
            bits += fromBits;
            while (bits >= toBits) {
                bits -= toBits;
                out.write((acc >>> bits) & maxv);
            }
        }
        if (pad) {
            if (bits > 0) {
                out.write((acc << (toBits - bits)) & maxv);
            }
        } else if (bits >= fromBits || ((acc << (toBits - bits)) & maxv) != 0) {
            throw new IllegalArgumentException("Invalid non-zero or excessive padding bits during bit conversion");
        }
        return out.toByteArray();
    }

    /**
     * Encodes arbitrary 8-bit bytes into a Bech32/Bech32m string by converting 8-bit bytes to 5-bit groups.
     */
    public static String encodeBytes(String hrp, byte[] rawBytes, Encoding encoding) {
        Objects.requireNonNull(rawBytes, "rawBytes must not be null");
        byte[] data5 = convertBits(rawBytes, 8, 5, true);
        return encode(hrp, data5, encoding);
    }

    /**
     * Decodes a Bech32/Bech32m string whose payload was encoded via {@link #encodeBytes} back to 8-bit bytes.
     */
    public static byte[] decodeBytes(String bech32) {
        Decoded decoded = decode(bech32);
        return convertBits(decoded.data5Bit(), 5, 8, false);
    }

    // -------------------------------------------------------------------------
    // SegWit Address Helpers (BIP-173 v0 / BIP-350 v1..v16)
    // -------------------------------------------------------------------------

    /**
     * Encodes a SegWit address: witness version {@code 0} uses {@link Encoding#BECH32} (program length 20 or 32),
     * and witness versions {@code 1..16} use {@link Encoding#BECH32M} (program length 2..40).
     */
    public static String encodeSegWit(String hrp, int witnessVersion, byte[] witnessProgram) {
        Objects.requireNonNull(witnessProgram, "witnessProgram must not be null");
        if (witnessVersion < 0 || witnessVersion > 16) {
            throw new IllegalArgumentException("SegWit witness version must be in [0, 16], got: " + witnessVersion);
        }
        if (witnessProgram.length < 2 || witnessProgram.length > 40) {
            throw new IllegalArgumentException("SegWit witness program length must be in [2, 40], got: " + witnessProgram.length);
        }
        if (witnessVersion == 0 && witnessProgram.length != 20 && witnessProgram.length != 32) {
            throw new IllegalArgumentException("SegWit v0 witness program must be 20 or 32 bytes, got: " + witnessProgram.length);
        }
        Encoding encoding = (witnessVersion == 0) ? Encoding.BECH32 : Encoding.BECH32M;
        byte[] prog5 = convertBits(witnessProgram, 8, 5, true);
        byte[] data = new byte[1 + prog5.length];
        data[0] = (byte) witnessVersion;
        System.arraycopy(prog5, 0, data, 1, prog5.length);
        return encode(hrp, data, encoding);
    }

    /**
     * Decodes and validates a SegWit address, enforcing Bech32 for witness version 0 and Bech32m for versions 1..16.
     */
    public static SegWitAddress decodeSegWit(String address) {
        Decoded decoded = decode(address);
        byte[] data5 = decoded.data5Bit();
        if (data5.length < 1) {
            throw new IllegalArgumentException("Empty SegWit data payload");
        }
        int version = data5[0] & 0xFF;
        if (version > 16) {
            throw new IllegalArgumentException("Invalid SegWit witness version: " + version);
        }
        Encoding expectedEncoding = (version == 0) ? Encoding.BECH32 : Encoding.BECH32M;
        if (decoded.encoding() != expectedEncoding) {
            throw new IllegalArgumentException("SegWit v" + version + " requires " + expectedEncoding + ", got " + decoded.encoding());
        }
        byte[] prog5 = Arrays.copyOfRange(data5, 1, data5.length);
        byte[] program = convertBits(prog5, 5, 8, false);
        if (program.length < 2 || program.length > 40) {
            throw new IllegalArgumentException("Invalid SegWit witness program length: " + program.length);
        }
        if (version == 0 && program.length != 20 && program.length != 32) {
            throw new IllegalArgumentException("SegWit v0 witness program must be 20 or 32 bytes, got: " + program.length);
        }
        return new SegWitAddress(decoded.hrp(), version, program, decoded.encoding());
    }

    // -------------------------------------------------------------------------
    // Internal Polymod & HRP Helpers
    // -------------------------------------------------------------------------

    private static String validateAndNormalizeHrp(String hrp) {
        if (hrp.isEmpty() || hrp.length() > 83) {
            throw new IllegalArgumentException("HRP length must be in [1, 83], got: " + hrp.length());
        }
        for (int i = 0; i < hrp.length(); i++) {
            char ch = hrp.charAt(i);
            if (ch < 33 || ch > 126) {
                throw new IllegalArgumentException("HRP character out of ASCII [33..126]: " + (int) ch);
            }
        }
        return hrp.toLowerCase(Locale.ROOT);
    }

    private static byte[] hrpExpand(String hrp) {
        int len = hrp.length();
        byte[] ret = new byte[len * 2 + 1];
        for (int i = 0; i < len; i++) {
            ret[i] = (byte) (hrp.charAt(i) >>> 5);
        }
        ret[len] = 0;
        for (int i = 0; i < len; i++) {
            ret[len + 1 + i] = (byte) (hrp.charAt(i) & 31);
        }
        return ret;
    }

    private static int polymod(byte[] values) {
        int chk = 1;
        for (byte v : values) {
            int top = chk >>> 25;
            chk = ((chk & 0x1ffffff) << 5) ^ (v & 0xFF);
            for (int i = 0; i < 5; i++) {
                if (((top >>> i) & 1) != 0) {
                    chk ^= GENERATORS[i];
                }
            }
        }
        return chk;
    }

    private static byte[] createChecksum(String hrp, byte[] data, int constant) {
        byte[] hrpExp = hrpExpand(hrp);
        byte[] combined = new byte[hrpExp.length + data.length + 6];
        System.arraycopy(hrpExp, 0, combined, 0, hrpExp.length);
        System.arraycopy(data, 0, combined, hrpExp.length, data.length);
        int mod = polymod(combined) ^ constant;
        byte[] checksum = new byte[6];
        for (int i = 0; i < 6; i++) {
            checksum[i] = (byte) ((mod >>> (5 * (5 - i))) & 31);
        }
        return checksum;
    }

    private static byte[] concat(byte[] a, byte[] b) {
        byte[] res = new byte[a.length + b.length];
        System.arraycopy(a, 0, res, 0, a.length);
        System.arraycopy(b, 0, res, a.length, b.length);
        return res;
    }
}
