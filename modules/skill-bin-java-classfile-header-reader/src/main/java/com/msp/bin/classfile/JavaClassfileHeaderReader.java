package com.msp.bin.classfile;

import java.io.ByteArrayInputStream;
import java.io.DataInputStream;
import java.io.IOException;
import java.util.HashMap;
import java.util.Map;
import java.util.Objects;

/**
 * Pure Java JVM {@code .class} file header and constant-pool reader extracting magic verification,
 * major/minor bytecode version, Java release number, access flags, and binary class name.
 */
public final class JavaClassfileHeaderReader {

    public record ClassHeaderInfo(
            int minorVersion,
            int majorVersion,
            int javaRelease,
            int constantPoolCount,
            int accessFlags,
            String className) {}

    private JavaClassfileHeaderReader() {
    }

    public static ClassHeaderInfo read(byte[] classBytes) {
        Objects.requireNonNull(classBytes, "classBytes must not be null");
        if (classBytes.length < 10) {
            throw new IllegalArgumentException("Truncated .class file");
        }
        try (DataInputStream in = new DataInputStream(new ByteArrayInputStream(classBytes))) {
            int magic = in.readInt();
            if (magic != 0xCAFEBABE) {
                throw new IllegalArgumentException("Invalid .class magic: 0x" + Integer.toHexString(magic));
            }
            int minor = in.readUnsignedShort();
            int major = in.readUnsignedShort();
            int cpCount = in.readUnsignedShort();

            Map<Integer, String> utf8Pool = new HashMap<>();
            Map<Integer, Integer> classNameIdx = new HashMap<>();

            for (int i = 1; i < cpCount; i++) {
                int tag = in.readUnsignedByte();
                switch (tag) {
                    case 1 -> utf8Pool.put(i, in.readUTF()); // CONSTANT_Utf8
                    case 3, 4, 9, 10, 11, 12, 17, 18 -> in.skipBytes(4);
                    case 5, 6 -> { in.skipBytes(8); i++; } // Long / Double take 2 slots
                    case 7 -> classNameIdx.put(i, in.readUnsignedShort()); // CONSTANT_Class
                    case 8, 16, 19, 20 -> in.skipBytes(2);
                    case 15 -> in.skipBytes(3); // MethodHandle
                    default -> throw new IllegalArgumentException("Unsupported constant pool tag: " + tag);
                }
            }
            int accessFlags = in.readUnsignedShort();
            int thisClass = in.readUnsignedShort();
            String internalName = utf8Pool.getOrDefault(classNameIdx.getOrDefault(thisClass, -1), "");
            int javaRelease = major >= 45 ? major - 44 : 0;
            return new ClassHeaderInfo(minor, major, javaRelease, cpCount, accessFlags, internalName.replace('/', '.'));
        } catch (IOException e) {
            throw new IllegalArgumentException("Failed to parse .class bytes: " + e.getMessage(), e);
        }
    }
}
