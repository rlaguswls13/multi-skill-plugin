package com.msp.dsl.ghalint;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertTrue;

class GitHubActionsYamlLinterTest {

    @Test
    void passesHardenedWorkflow() {
        String yaml = """
                name: CI
                on: [push]
                permissions:
                  contents: read
                jobs:
                  build:
                    runs-on: ubuntu-latest
                    timeout-minutes: 20
                    steps:
                      - uses: actions/checkout@11bd71901bbe5b1630ceea73d27597364c9af683
                      - run: echo "safe"
                """;
        assertTrue(GitHubActionsYamlLinter.lint(yaml).isEmpty());
    }

    @Test
    void detectsScriptInjectionAndUnpinnedAction() {
        String yaml = """
                name: PR Check
                on: [pull_request]
                jobs:
                  check:
                    runs-on: ubuntu-latest
                    steps:
                      - uses: actions/checkout@v4
                      - run: |
                          echo "${{ github.event.pull_request.title }}"
                """;
        var findings = GitHubActionsYamlLinter.lint(yaml);
        assertTrue(findings.stream().anyMatch(f -> f.ruleId().equals("GHA001")));
        assertTrue(findings.stream().anyMatch(f -> f.ruleId().equals("GHA002")));
        assertTrue(findings.stream().anyMatch(f -> f.ruleId().equals("GHA003") && f.severity() == GitHubActionsYamlLinter.Severity.ERROR));
        assertTrue(findings.stream().anyMatch(f -> f.ruleId().equals("GHA004")));
    }

    @Test
    void allowsLocalRelativeActionPath() {
        String yaml = """
                permissions:
                  contents: read
                jobs:
                  local:
                    timeout-minutes: 5
                    steps:
                      - uses: ./.github/actions/setup
                """;
        assertTrue(GitHubActionsYamlLinter.lint(yaml).isEmpty());
    }
}
