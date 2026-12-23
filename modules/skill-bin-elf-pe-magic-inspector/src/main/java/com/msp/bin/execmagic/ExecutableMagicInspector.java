package com.msp.bin.execmagic;

/**
 * Pure Java 21 executable binary magic-header inspector (ELF, PE/MZ, Mach-O, WebAssembly, Java Class).
 */
public final class ExecutableMagicInspector {

    public enum Format { ELF, PE_MZ, MACH_O_32, MACH_O_64, MACH_O_FAT, WASM, JAVA_CLASS, UNKNOWN }
    public record ExecHeader(Format format, int bits, String endianness, String archHint) {}

    private ExecutableMagicInspector() {}

    public static ExecHeader inspect(byte[] data) {
        if (data == null || data.length < 4) {
            return new ExecHeader(Format.UNKNOWN, 0, "UNKNOWN", "unknown");
        }
        int b0 = data[0] & 0xFF, b1 = data[1] & 0xFF, b2 = data[2] & 0xFF, b3 = data[3] & 0xFF;

        if (b0 == 0x7F && b1 == 'E' && b2 == 'L' && b3 == 'F') {
            int bits = data.length > 4 ? (data[4] == 2 ? 64 : data[4] == 1 ? 32 : 0) : 0;
            String endian = data.length > 5 ? (data[5] == 1 ? "LITTLE" : data[5] == 2 ? "BIG" : "UNKNOWN") : "UNKNOWN";
            String arch = "elf";
            if (data.length >= 20) {
                int machine = "LITTLE".equals(endian)
                        ? ((data[18] & 0xFF) | ((data[19] & 0xFF) << 8))
                        : (((data[18] & 0xFF) << 8) | (data[19] & 0xFF));
                arch = switch (machine) {
                    case 0x3E -> "x86_64";
                    case 0xB7 -> "aarch64";
                    case 0x03 -> "x86";
                    case 0xF3 -> "riscv";
                    default -> "machine_0x" + Integer.toHexString(machine);
                };
            }
            return new ExecHeader(Format.ELF, bits, endian, arch);
        }
        if (b0 == 'M' && b1 == 'Z') {
            return new ExecHeader(Format.PE_MZ, 0, "LITTLE", "windows-pe");
        }
        if (b0 == 0x00 && b1 == 'a' && b2 == 's' && b3 == 'm') {
            return new ExecHeader(Format.WASM, 32, "LITTLE", "wasm32");
        }
        if (b0 == 0xCA && b1 == 0xFE && b2 == 0xBA && b3 == 0xBE) {
            return new ExecHeader(Format.JAVA_CLASS, 32, "BIG", "jvm");
        }
        if (b0 == 0xCF && b1 == 0xFA && b2 == 0xED && b3 == 0xFE) {
            return new ExecHeader(Format.MACH_O_64, 64, "LITTLE", "mach-o");
        }
        if (b0 == 0xCE && b1 == 0xFA && b2 == 0xED && b3 == 0xFE) {
            return new ExecHeader(Format.MACH_O_32, 32, "LITTLE", "mach-o");
        }
        if (b0 == 0xBE && b1 == 0xBA && b2 == 0xFE && b3 == 0xCA) {
            return new ExecHeader(Format.MACH_O_FAT, 0, "BIG", "universal");
        }
        return new ExecHeader(Format.UNKNOWN, 0, "UNKNOWN", "unknown");
    }
}
