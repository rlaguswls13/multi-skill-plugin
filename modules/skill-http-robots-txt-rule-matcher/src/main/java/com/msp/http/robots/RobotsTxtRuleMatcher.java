package com.msp.http.robots;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.OptionalDouble;
import java.util.regex.Pattern;

/**
 * RFC 9309 {@code robots.txt} parser and rule matcher supporting User-agent group matching,
 * wildcard ({@code *}) and end-anchor ({@code $}) patterns, longest-match precedence (Allow wins ties),
 * {@code Crawl-delay}, and {@code Sitemap} extraction.
 */
public final class RobotsTxtRuleMatcher {

    public record Rule(boolean allow, String pattern, Pattern compiled) {}

    public static final class AgentGroup {
        private final List<Rule> rules = new ArrayList<>();
        private Double crawlDelaySeconds;

        public List<Rule> rules() {
            return Collections.unmodifiableList(rules);
        }

        public OptionalDouble crawlDelaySeconds() {
            return crawlDelaySeconds == null ? OptionalDouble.empty() : OptionalDouble.of(crawlDelaySeconds);
        }
    }

    private final Map<String, AgentGroup> groups;
    private final List<String> sitemaps;

    private RobotsTxtRuleMatcher(Map<String, AgentGroup> groups, List<String> sitemaps) {
        this.groups = groups;
        this.sitemaps = List.copyOf(sitemaps);
    }

    public static RobotsTxtRuleMatcher parse(String robotsTxt) {
        Objects.requireNonNull(robotsTxt, "robotsTxt cannot be null");
        Map<String, AgentGroup> groups = new LinkedHashMap<>();
        List<String> sitemaps = new ArrayList<>();
        List<String> currentAgents = new ArrayList<>();
        boolean seenDirectiveAfterAgent = false;

        for (String rawLine : robotsTxt.split("\\r?\\n")) {
            int commentIdx = rawLine.indexOf('#');
            String line = (commentIdx >= 0 ? rawLine.substring(0, commentIdx) : rawLine).trim();
            if (line.isEmpty()) {
                continue;
            }
            int colon = line.indexOf(':');
            if (colon <= 0) {
                continue;
            }
            String field = line.substring(0, colon).trim().toLowerCase(Locale.ROOT);
            String value = line.substring(colon + 1).trim();

            switch (field) {
                case "user-agent" -> {
                    if (seenDirectiveAfterAgent) {
                        currentAgents.clear();
                        seenDirectiveAfterAgent = false;
                    }
                    String agent = value.toLowerCase(Locale.ROOT);
                    if (!agent.isEmpty()) {
                        currentAgents.add(agent);
                        groups.computeIfAbsent(agent, k -> new AgentGroup());
                    }
                }
                case "allow", "disallow" -> {
                    seenDirectiveAfterAgent = true;
                    if (value.isEmpty() && "disallow".equals(field)) {
                        continue;
                    }
                    boolean allow = "allow".equals(field);
                    Rule rule = new Rule(allow, value, compilePattern(value));
                    for (String agent : currentAgents) {
                        groups.get(agent).rules.add(rule);
                    }
                }
                case "crawl-delay" -> {
                    seenDirectiveAfterAgent = true;
                    try {
                        double delay = Double.parseDouble(value);
                        for (String agent : currentAgents) {
                            groups.get(agent).crawlDelaySeconds = delay;
                        }
                    } catch (NumberFormatException ignored) {
                        // Ignore malformed crawl-delay
                    }
                }
                case "sitemap" -> {
                    if (!value.isEmpty()) {
                        sitemaps.add(value);
                    }
                }
                default -> {
                    // Ignore unknown directives
                }
            }
        }
        return new RobotsTxtRuleMatcher(groups, sitemaps);
    }

    public boolean isAllowed(String userAgent, String path) {
        Objects.requireNonNull(userAgent, "userAgent cannot be null");
        Objects.requireNonNull(path, "path cannot be null");
        AgentGroup group = selectGroup(userAgent);
        if (group == null) {
            return true;
        }
        Rule best = null;
        for (Rule r : group.rules) {
            if (r.compiled().matcher(path).find()) {
                if (best == null
                        || r.pattern().length() > best.pattern().length()
                        || (r.pattern().length() == best.pattern().length() && r.allow() && !best.allow())) {
                    best = r;
                }
            }
        }
        return best == null || best.allow();
    }

    public OptionalDouble crawlDelaySeconds(String userAgent) {
        AgentGroup group = selectGroup(userAgent);
        return group == null ? OptionalDouble.empty() : group.crawlDelaySeconds();
    }

    public List<String> sitemaps() {
        return sitemaps;
    }

    private AgentGroup selectGroup(String userAgent) {
        String ua = userAgent.toLowerCase(Locale.ROOT);
        String bestAgent = null;
        for (String key : groups.keySet()) {
            if ("*".equals(key)) {
                continue;
            }
            if (ua.contains(key)) {
                if (bestAgent == null || key.length() > bestAgent.length()) {
                    bestAgent = key;
                }
            }
        }
        if (bestAgent != null) {
            return groups.get(bestAgent);
        }
        return groups.get("*");
    }

    private static Pattern compilePattern(String robotsPattern) {
        StringBuilder regex = new StringBuilder("^");
        for (int i = 0; i < robotsPattern.length(); i++) {
            char c = robotsPattern.charAt(i);
            if (c == '*') {
                regex.append(".*");
            } else if (c == '$' && i == robotsPattern.length() - 1) {
                regex.append('$');
            } else {
                regex.append(Pattern.quote(String.valueOf(c)));
            }
        }
        return Pattern.compile(regex.toString());
    }
}
