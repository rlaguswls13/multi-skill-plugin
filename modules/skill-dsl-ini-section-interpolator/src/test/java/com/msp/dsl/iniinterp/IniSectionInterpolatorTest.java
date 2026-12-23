package com.msp.dsl.iniinterp;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class IniSectionInterpolatorTest {

    @Test
    void resolvesSameAndCrossSectionPlaceholders() {
        String ini = """
                [server]
                host = db.internal
                port = 5432
                [app]
                url = postgres://${server.host}:${server.port}/main
                label = app-${server.port}
                """;
        var cfg = IniSectionInterpolator.parseAndInterpolate(ini);
        assertEquals("postgres://db.internal:5432/main", cfg.get("app").get("url"));
        assertEquals("app-5432", cfg.get("app").get("label"));
    }

    @Test
    void detectsCircularReferences() {
        String ini = "[a]\nx = ${y}\ny = ${x}\n";
        assertThrows(IllegalArgumentException.class, () -> IniSectionInterpolator.parseAndInterpolate(ini));
    }

    @Test
    void ignoresCommentsAndBlankLines() {
        var cfg = IniSectionInterpolator.parseAndInterpolate("# comment\n; semi\n[s]\nk = v\n");
        assertEquals("v", cfg.get("s").get("k"));
    }
}
