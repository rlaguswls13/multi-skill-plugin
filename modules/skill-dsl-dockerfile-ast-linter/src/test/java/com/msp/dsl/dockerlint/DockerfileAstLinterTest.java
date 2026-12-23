package com.msp.dsl.dockerlint;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class DockerfileAstLinterTest {

    @Test
    void passesCleanPinnedNonRootDockerfile() {
        String df = """
                FROM eclipse-temurin:21-jre-alpine
                WORKDIR /app
                COPY app.jar /app/app.jar
                USER 1001
                ENTRYPOINT ["java", "-jar", "/app/app.jar"]
                """;
        var report = DockerfileAstLinter.lint(df);
        assertEquals(5, report.instructions().size());
        assertTrue(report.issues().isEmpty());
        assertFalse(report.hasErrors());
    }

    @Test
    void flagsLatestTagAddAndMissingUser() {
        String df = """
                FROM ubuntu:latest
                ADD app.jar /app/
                RUN apt-get update && \\
                    apt-get install -y curl
                """;
        var report = DockerfileAstLinter.lint(df);
        assertEquals(3, report.instructions().size());
        assertTrue(report.issues().stream().anyMatch(i -> i.ruleId().equals("DL3007")));
        assertTrue(report.issues().stream().anyMatch(i -> i.ruleId().equals("DL3020")));
        assertTrue(report.issues().stream().anyMatch(i -> i.ruleId().equals("DL3015")));
        assertTrue(report.issues().stream().anyMatch(i -> i.ruleId().equals("DL3002")));
    }

    @Test
    void errorsWhenFromInstructionMissing() {
        var report = DockerfileAstLinter.lint("RUN echo hello");
        assertTrue(report.hasErrors());
        assertTrue(report.issues().stream().anyMatch(i -> i.ruleId().equals("DL0001")));
    }
}
