package com.msp.sys.osdetect;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class OsDistroArchDetectorTest {

    @Test
    void classifiesOsFamiliesAndCpuArchitectures() {
        var win = OsDistroArchDetector.classify("Windows 11", "10.0", "amd64");
        assertEquals("windows-x86_64", win.platformTag());

        var mac = OsDistroArchDetector.classify("Mac OS X", "14.5", "aarch64");
        assertEquals("macos-arm64", mac.platformTag());

        var lin = OsDistroArchDetector.classify("Linux", "6.8", "x86_64");
        assertEquals("linux-x86_64", lin.platformTag());
    }

    @Test
    void parsesLinuxOsReleaseKeyValues() {
        String content = """
                NAME="Ubuntu"
                VERSION_ID="24.04"
                ID=ubuntu
                # comment
                """;
        var map = OsDistroArchDetector.parseOsRelease(content);
        assertEquals("Ubuntu", map.get("NAME"));
        assertEquals("24.04", map.get("VERSION_ID"));
        assertEquals("ubuntu", map.get("ID"));
    }

    @Test
    void detectsCurrentHostPlatform() {
        var info = OsDistroArchDetector.detectCurrent();
        assertNotEquals(OsDistroArchDetector.OsFamily.UNKNOWN, info.osFamily());
    }
}
