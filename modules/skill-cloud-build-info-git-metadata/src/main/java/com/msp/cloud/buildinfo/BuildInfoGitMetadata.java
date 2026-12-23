package com.msp.cloud.buildinfo;

import java.util.Objects;
import java.util.Properties;

/**
 * Pure Java 21 immutable build and Git release metadata descriptor.
 */
public record BuildInfoGitMetadata(String appName, String version, String gitCommit, String gitBranch, String buildTimeIso) {

    public BuildInfoGitMetadata {
        Objects.requireNonNull(appName, "appName must not be null");
        Objects.requireNonNull(version, "version must not be null");
        gitCommit = gitCommit == null ? "unknown" : gitCommit;
        gitBranch = gitBranch == null ? "unknown" : gitBranch;
        buildTimeIso = buildTimeIso == null ? "" : buildTimeIso;
    }

    public String shortCommit() {
        return gitCommit.length() > 7 ? gitCommit.substring(0, 7) : gitCommit;
    }

    public Properties toProperties() {
        Properties p = new Properties();
        p.setProperty("app.name", appName);
        p.setProperty("app.version", version);
        p.setProperty("git.commit", gitCommit);
        p.setProperty("git.branch", gitBranch);
        p.setProperty("build.time", buildTimeIso);
        return p;
    }

    public static BuildInfoGitMetadata fromProperties(Properties p) {
        Objects.requireNonNull(p, "properties must not be null");
        return new BuildInfoGitMetadata(
                p.getProperty("app.name", "unknown"),
                p.getProperty("app.version", "0.0.0"),
                p.getProperty("git.commit", "unknown"),
                p.getProperty("git.branch", "unknown"),
                p.getProperty("build.time", ""));
    }
}
